import { createServer } from "node:http";
import { Pool } from "pg";
import { createRemoteJWKSet, jwtVerify } from "jose";
import { createHash } from "node:crypto";

const pool = new Pool({ connectionString: process.env.DATABASE_URL, max: 4, ssl: { rejectUnauthorized: true } });
const issuer = process.env.NEON_AUTH_BASE_URL;
const jwks = process.env.NEON_AUTH_JWKS_URL ? createRemoteJWKSet(new URL(process.env.NEON_AUTH_JWKS_URL)) : null;
const perms = { owner:["members","documents","approvals","audit"], admin:["members","documents","approvals","audit"], author:["documents","approvals"], signer:["documents","sign"], approver:["documents","approve"], auditor:["documents","audit"], viewer:["documents"] };
const roles = new Set(Object.keys(perms));
const hash = v => createHash("sha256").update(v).digest("hex");
const canonical = v => Array.isArray(v) ? "["+v.map(canonical).join(",")+"]" : v && typeof v==="object" ? "{"+Object.keys(v).sort().map(k=>JSON.stringify(k)+":"+canonical(v[k])).join(",")+"}" : JSON.stringify(v);
function reply(res,status,data) { const b=JSON.stringify(data); res.writeHead(status,{"content-type":"application/json; charset=utf-8","cache-control":"no-store","x-content-type-options":"nosniff","content-length":Buffer.byteLength(b)}); res.end(b); }
async function readBody(req) { const chunks=[]; let size=0; for await(const c of req){size+=c.length;if(size>262144)throw Object.assign(new Error("Request too large"),{status:413});chunks.push(c);} try{return JSON.parse(Buffer.concat(chunks).toString("utf8")||"{}");}catch{throw Object.assign(new Error("Invalid JSON"),{status:400});} }
async function identity(req) { const h=req.headers.authorization||""; if(!h.startsWith("Bearer ")||!jwks||!issuer)return null; try{const {payload}=await jwtVerify(h.slice(7),jwks,{issuer});return typeof payload.sub==="string"&&payload.sub?{id:payload.sub,email:payload.email||null}:null;}catch{return null;} }
async function tx(userId,fn) { const c=await pool.connect(); try{await c.query("BEGIN");await c.query("SET LOCAL ROLE signeasy_api");await c.query("SELECT set_config('app.user_id',$1,true)",[userId]);const v=await fn(c);await c.query("COMMIT");return v;}catch(e){await c.query("ROLLBACK");throw e;}finally{c.release();} }
async function member(c,org,user){const r=await c.query("SELECT role FROM organisation_memberships WHERE organisation_id=$1 AND user_id=$2 AND status='active'",[org,user]);return r.rows[0]?.role||null;}
function need(role,action){if(!perms[role]?.includes(action))throw Object.assign(new Error("Forbidden"),{status:403});}
async function audit(c,org,user,type,kind,id,payload={}){await c.query("SELECT pg_advisory_xact_lock(hashtext($1))",[org]);const r=await c.query("SELECT event_hash FROM audit_events WHERE organisation_id=$1 ORDER BY id DESC LIMIT 1",[org]);const prev=r.rows[0]?.event_hash||"0".repeat(64);const event={organisationId:org,actorUserId:user,eventType:type,resourceType:kind,resourceId:id,payload,previousHash:prev};await c.query("INSERT INTO audit_events(organisation_id,actor_user_id,event_type,resource_type,resource_id,event_payload,previous_hash,event_hash) VALUES($1,$2,$3,$4,$5,$6,$7,$8)",[org,user,type,kind,id,payload,prev,hash(canonical(event))]);}
const server=createServer(async(req,res)=>{
 try{
  const url=new URL(req.url,"http://localhost"), path=url.pathname;
  const origin=req.headers.origin, appOrigin=process.env.APP_ORIGIN;
  if(origin){if(!appOrigin||origin!==appOrigin){reply(res,403,{error:"Origin not allowed"});return;}res.setHeader("access-control-allow-origin",appOrigin);res.setHeader("vary","Origin");}
  if(req.method==="OPTIONS"){res.writeHead(204,{"access-control-allow-methods":"GET,POST,OPTIONS","access-control-allow-headers":"authorization,content-type"});res.end();return;}
  if(req.method==="GET"&&path==="/health"){try{await pool.query("SELECT 1");reply(res,200,{ok:true,service:"signeasy-institutional-api",database:"ok"});}catch{reply(res,503,{ok:false,database:"unavailable"});}return;}
  if(!["GET","POST"].includes(req.method)){reply(res,405,{error:"Method not allowed"});return;}
  const user=await identity(req);if(!user){reply(res,401,{error:"Unauthorised"});return;}
  if(req.method==="GET"&&path==="/v1/me"){reply(res,200,{id:user.id,email:user.email});return;}
  if(req.method==="GET"&&path==="/v1/organisations"){
   const data=await tx(user.id,async c=>(await c.query("SELECT o.id,o.name,o.status,m.role FROM organisations o JOIN organisation_memberships m ON m.organisation_id=o.id WHERE m.user_id=$1 AND m.status='active' ORDER BY o.created_at DESC",[user.id])).rows);
   reply(res,200,{organisations:data});return;
  }
  if(req.method==="POST"&&path==="/v1/organisations"){
   const d=await readBody(req),name=String(d.name||"").trim();if(name.length<2||name.length>200){reply(res,400,{error:"Name must be 2–200 characters"});return;}
   const org=await tx(user.id,async c=>{const o=(await c.query("INSERT INTO organisations(name,created_by) VALUES($1,$2) RETURNING id,name,status,created_at",[name,user.id])).rows[0];await c.query("INSERT INTO organisation_memberships(organisation_id,user_id,role,status) VALUES($1,$2,'owner','active')",[o.id,user.id]);await audit(c,o.id,user.id,"ORGANISATION_CREATED","organisation",o.id,{name});return o;});
   reply(res,201,{organisation:org});return;
  }
  const decision=path.match(/^\/v1\/approvals\/([0-9a-f-]{36})\/decision$/i);
  if(req.method==="POST"&&decision){
   const d=await readBody(req);if(typeof d.approve!=="boolean"){reply(res,400,{error:"approve must be boolean"});return;}
   const out=await tx(user.id,async c=>{const w=(await c.query("SELECT id,organisation_id,document_id,status FROM approval_workflows WHERE id=$1 FOR UPDATE",[decision[1]])).rows[0];if(!w)throw Object.assign(new Error("Workflow not found"),{status:404});if(!await member(c,w.organisation_id,user.id))throw Object.assign(new Error("Membership required"),{status:403});const step=(await c.query("SELECT id,approver_user_id,sequence FROM approval_steps WHERE workflow_id=$1 AND decision='pending' ORDER BY sequence LIMIT 1 FOR UPDATE",[w.id])).rows[0];if(w.status!=="pending"||!step)throw Object.assign(new Error("Workflow is no longer pending"),{status:409});if(step.approver_user_id!==user.id)throw Object.assign(new Error("Only the next assigned approver can decide"),{status:403});const dec=d.approve?"approved":"rejected";await c.query("UPDATE approval_steps SET decision=$1,comment=$2,decided_at=now() WHERE id=$3",[dec,String(d.comment||"").slice(0,2000)||null,step.id]);const left=(await c.query("SELECT count(*)::int n FROM approval_steps WHERE workflow_id=$1 AND decision='pending'",[w.id])).rows[0].n;const status=!d.approve?"rejected":left===0?"approved":"pending";await c.query("UPDATE approval_workflows SET status=$1,completed_at=CASE WHEN $1 IN ('approved','rejected') THEN now() ELSE NULL END WHERE id=$2",[status,w.id]);if(status!=="pending")await c.query("UPDATE documents SET status=$1,updated_at=now() WHERE id=$2 AND organisation_id=$3",[status,w.document_id,w.organisation_id]);await audit(c,w.organisation_id,user.id,"APPROVAL_"+dec.toUpperCase(),"approval",w.id,{sequence:step.sequence});return {workflowId:w.id,status};});
   reply(res,200,out);return;
  }
  const m=path.match(/^\/v1\/organisations\/([0-9a-f-]{36})(?:\/(members|documents|approvals|audit))?$/i);
  if(!m){reply(res,404,{error:"Not found"});return;}
  const org=m[1],resource=m[2]||"";
  const out=await tx(user.id,async c=>{
   const role=await member(c,org,user.id);if(!role)throw Object.assign(new Error("Organisation membership required"),{status:403});
   if(req.method==="GET"&&resource==="members"){need(role,"members");return {members:(await c.query("SELECT user_id,role,status,created_at FROM organisation_memberships WHERE organisation_id=$1 ORDER BY created_at",[org])).rows};}
   if(req.method==="POST"&&resource==="members"){need(role,"members");const d=await readBody(req),target=String(d.userId||""),r=String(d.role||"viewer");if(!target||!roles.has(r))throw Object.assign(new Error("Valid userId and role required"),{status:400});if(role!=="owner"&&["owner","admin"].includes(r))throw Object.assign(new Error("Only an owner can assign owner/admin"),{status:403});const found=await c.query('SELECT id FROM neon_auth."user" WHERE id=$1',[target]);if(!found.rowCount)throw Object.assign(new Error("User account not found"),{status:404});const row=(await c.query("INSERT INTO organisation_memberships(organisation_id,user_id,role,status) VALUES($1,$2,$3,'active') ON CONFLICT(organisation_id,user_id) DO UPDATE SET role=EXCLUDED.role,status='active' RETURNING user_id,role,status",[org,target,r])).rows[0];await audit(c,org,user.id,"MEMBER_ROLE_ASSIGNED","membership",target,{role:r});return {member:row};}
   if(req.method==="GET"&&resource==="documents"){need(role,"documents");return {documents:(await c.query("SELECT id,filename,sha256,status,created_by,created_at FROM documents WHERE organisation_id=$1 ORDER BY created_at DESC LIMIT 100",[org])).rows};}
   if(req.method==="POST"&&resource==="documents"){need(role,"documents");const d=await readBody(req),filename=String(d.filename||"").trim(),key=String(d.storageKey||""),digest=String(d.sha256||"").toLowerCase();if(!filename||filename.length>255||!key||key.includes("..")||!/^[a-f0-9]{64}$/.test(digest))throw Object.assign(new Error("Valid filename, storageKey and SHA-256 required"),{status:400});const doc=(await c.query("INSERT INTO documents(organisation_id,created_by,filename,storage_key,sha256) VALUES($1,$2,$3,$4,$5) RETURNING id,filename,sha256,status,created_at",[org,user.id,filename,key,digest])).rows[0];await audit(c,org,user.id,"DOCUMENT_REGISTERED","document",doc.id,{filename,sha256:digest});return {document:doc};}
   if(req.method==="GET"&&resource==="approvals"){need(role,"approvals");return {approvals:(await c.query("SELECT id,document_id,document_sha256,submitted_by,status,created_at,completed_at FROM approval_workflows WHERE organisation_id=$1 ORDER BY created_at DESC LIMIT 100",[org])).rows};}
   if(req.method==="POST"&&resource==="approvals"){need(role,"approvals");const d=await readBody(req),docId=String(d.documentId||""),ids=Array.isArray(d.approverUserIds)?d.approverUserIds:[];if(!docId||ids.length<1||ids.length>10||new Set(ids).size!==ids.length||ids.includes(user.id))throw Object.assign(new Error("Supply a document and 1–10 unique approvers other than the submitter"),{status:400});const doc=await c.query("SELECT id,sha256 FROM documents WHERE id=$1 AND organisation_id=$2 FOR UPDATE",[docId,org]);if(!doc.rowCount)throw Object.assign(new Error("Document not found"),{status:404});for(const id of ids){const a=await c.query("SELECT role FROM organisation_memberships WHERE organisation_id=$1 AND user_id=$2 AND status='active'",[org,id]);if(!a.rowCount||!["owner","admin","approver"].includes(a.rows[0].role))throw Object.assign(new Error("Approvers must be active approver/admin/owner members"),{status:400});}const w=(await c.query("INSERT INTO approval_workflows(organisation_id,document_id,document_sha256,submitted_by) VALUES($1,$2,$3,$4) RETURNING id,status,created_at",[org,docId,doc.rows[0].sha256,user.id])).rows[0];for(let i=0;i<ids.length;i++)await c.query("INSERT INTO approval_steps(workflow_id,approver_user_id,sequence) VALUES($1,$2,$3)",[w.id,ids[i],i+1]);await c.query("UPDATE documents SET status='pending_approval',updated_at=now() WHERE id=$1",[docId]);await audit(c,org,user.id,"APPROVAL_SUBMITTED","approval",w.id,{documentId:docId,approvers:ids});return {workflow:w};}
   if(req.method==="GET"&&resource==="audit"){need(role,"audit");return {events:(await c.query("SELECT id,actor_user_id,event_type,resource_type,resource_id,event_payload,previous_hash,event_hash,created_at FROM audit_events WHERE organisation_id=$1 ORDER BY id DESC LIMIT 200",[org])).rows};}
   return null;
  });
  if(out===null){reply(res,404,{error:"Not found"});return;}reply(res,req.method==="POST"?201:200,out);
 }catch(e){const status=e.status||500;reply(res,status,{error:status>=500?"Internal server error":e.message});}
});
server.listen(Number(process.env.PORT||10000),"0.0.0.0");
