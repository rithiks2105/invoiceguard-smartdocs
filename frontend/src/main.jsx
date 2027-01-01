import React,{useState,useEffect,useRef} from 'react';
import {createRoot} from 'react-dom/client';
import './style.css';

const fields=[['vendorName','Supplier'],['invoiceNumber','Invoice number'],['invoiceDate','Invoice date','date'],['dueDate','Due date','date'],['currency','Currency'],['subtotal','Subtotal','number'],['tax','Tax','number'],['total','Invoice total','number']];
const labels={READY:'Ready for review',NEEDS_REVIEW:'Needs review',DUPLICATE:'Duplicate detected',APPROVED:'Approved'};
async function api(path,options={}){
  const r=await fetch('/api/invoices'+path,options);
  if(!r.ok){let message='Request failed ('+r.status+').';try{message=(await r.json()).message||message;}catch{}throw Error(message);}
  return r.json();
}
const json=(method,body)=>({method,headers:{'Content-Type':'application/json'},body:JSON.stringify(body)});
const clone=o=>structuredClone(o);
function ImagePreview({url}){
  const [rotation,setRotation]=useState(0);
  const [ratio,setRatio]=useState(null);
  const turned=rotation%180!==0;
  const displayRatio=ratio?(turned?1/ratio:ratio):1;
  return <div className="image-preview"><div className="image-controls"><button className="secondary" onClick={()=>setRotation(r=>(r+270)%360)}>↶ Rotate left</button><button className="secondary" onClick={()=>setRotation(r=>(r+90)%360)}>↷ Rotate right</button><span>Preview only</span></div><div className="image-stage" style={{aspectRatio:displayRatio}}><img alt="Original invoice" src={url} onLoad={e=>setRatio(e.currentTarget.naturalWidth/e.currentTarget.naturalHeight)} style={{width:turned&&ratio?ratio*100+'%':'100%',transform:'translate(-50%, -50%) rotate('+rotation+'deg)'}}/></div></div>;
}
function App(){
  const [list,setList]=useState([]),[selected,setSelected]=useState(null),[draft,setDraft]=useState(null);
  const [busy,setBusy]=useState(false),[error,setError]=useState(''),[confirm,setConfirm]=useState(false),[dirty,setDirty]=useState(false),[filter,setFilter]=useState('ALL'),[showRaw,setShowRaw]=useState(false);
  const fileInput=useRef();
  function select(v){setSelected(v);setDraft(clone(v.data));setDirty(false);setConfirm(false);setShowRaw(false);}
  async function refresh(){setList(await api(''));}
  useEffect(()=>{refresh().catch(e=>setError(e.message+' Is Spring Boot running?'));},[]);
  async function run(fn){setBusy(true);setError('');try{await fn();}catch(e){setError(e.message);}finally{setBusy(false);}}
  function upload(file){if(!file)return;run(async()=>{const fd=new FormData();fd.append('file',file);select(await api('/upload',{method:'POST',body:fd}));await refresh();});}
  function edit(key,value){setDraft(d=>({...d,[key]:value}));setDirty(true);setConfirm(false);}
  function editLine(i,k,v){edit('lineItems',draft.lineItems.map((x,j)=>i===j?{...x,[k]:v}:x));}
  function formatValue(v,type){return v===''?null:type==='number'?Number(v):v;}
  const approved=selected?.status==='APPROVED';
  function save(){run(async()=>{select(await api('/'+selected.id,json('PUT',{version:selected.version,data:draft})));await refresh();});}
  function retry(){run(async()=>{select(await api("/"+selected.id+"/retry-extraction",json("POST",{version:selected.version})));await refresh();});}
  function approve(){run(async()=>{select(await api('/'+selected.id+'/approve',json('POST',{version:selected.version,confirmed:confirm})));await refresh();});}
  return <div className="shell">
    <aside className="sidebar">
      <div className="brand"><span className="logo">✓</span><div>InvoiceGuard<small>ACCOUNTS WORKSPACE</small></div></div>
      <button className="primary upload" disabled={busy} onClick={()=>fileInput.current.click()}>＋ Upload invoice</button>
      <input ref={fileInput} type="file" accept=".pdf,.png,.jpg,.jpeg" hidden onChange={e=>{upload(e.target.files[0]);e.target.value='';}}/>
      <div className="nav-title">INVOICE QUEUE <span>{list.length}</span></div>
      <label className="filter"><span>Filter status</span><select value={filter} onChange={e=>setFilter(e.target.value)}>{['ALL',...Object.keys(labels)].map(s=><option key={s} value={s}>{labels[s]||'All invoices'}</option>)}</select></label>
      <div className="queue">{list.filter(v=>filter==='ALL'||v.status===filter).map(v=><button key={v.id} className={'queue-item '+(selected?.id===v.id?'active':'')} disabled={busy} onClick={()=>run(async()=>select(await api('/'+v.id)))}>
        <strong>{v.data.vendorName||'Unnamed supplier'}</strong><span>{v.data.invoiceNumber||v.filename}</span><em className={'status '+v.status}>{labels[v.status]}</em>
      </button>)}</div>
      <div className="sidefoot">Review prototype<br/>Use synthetic invoices only.{import.meta.env.VITE_HOSTED_DEMO==='true'&&<><br/><a style={{color:'#b8d5ff'}} href="https://github.com/rithiks2105/invoiceguard-smartdocs/tree/main/sample-invoices" target="_blank" rel="noreferrer">Download test invoices</a></>}</div>
    </aside>
    <main>
      <header><div><p className="eyebrow">ACCOUNTS PAYABLE</p><h1>Invoice verification</h1></div><button className="secondary" disabled={busy} onClick={()=>run(refresh)}>↻ Refresh queue</button></header>
      <section className="metrics">{[['Total invoices',list.length],['Needs attention',list.filter(v=>['NEEDS_REVIEW','DUPLICATE'].includes(v.status)).length],['Ready',list.filter(v=>v.status==='READY').length],['Approved',list.filter(v=>v.status==='APPROVED').length]].map(([label,n])=><div key={label}><span>{label}</span><strong>{n}</strong></div>)}</section>
      {busy&&<div role="status" className="notice">Working… invoice extraction can take up to 90 seconds.</div>}
      {error&&<div role="alert" className="error">{error}</div>}
      {!selected?<section className="empty" onDragOver={e=>e.preventDefault()} onDrop={e=>{e.preventDefault();if(!busy)upload(e.dataTransfer.files[0]);}}><span className="doc-icon">▤</span><h2>Choose an invoice to review</h2><p>Upload a PDF, JPG or PNG to extract fields and check for errors.</p><button className="primary" disabled={busy} onClick={()=>fileInput.current.click()}>Select invoice</button><small>Maximum file size: 8 MB</small></section>:
      <section className="review">
        <div className="review-header"><div><h2>{selected.filename}</h2><p>Invoice #{selected.id} · {selected.extractionState==='FAILED'?'AI unavailable — manual review': 'AI extracted · verify against original'}</p></div><span className={'status '+selected.status}>{labels[selected.status]}</span></div>
        <div className="split">
          <section className="panel original"><div className="panel-top"><h3>Original document</h3><a href={'/api/invoices/'+selected.id+'/document'} target="_blank" rel="noreferrer">Open ↗</a></div>
            {selected.mimeType==='application/pdf'?<iframe title="Original invoice" src={'/api/invoices/'+selected.id+'/document#navpanes=0&view=FitH'}/>:<ImagePreview key={selected.id} url={'/api/invoices/'+selected.id+'/document'}/>}
          </section>
          <section className="panel extract"><div className="panel-top"><h3>Extracted details</h3><button className="link" onClick={()=>setShowRaw(!showRaw)}>{showRaw?'Hide':'Show'} original extraction</button></div>
            {showRaw&&<pre>{JSON.stringify(selected.originalData,null,2)}</pre>}
            {selected.extractionState==='FAILED'&&<div className="error"><strong>Automatic extraction unavailable</strong><p>{selected.data.extractionNotes?.[0]||"Review the original or retry."}</p>{!selected.updatedAt&&!approved&&<button className="secondary" disabled={busy||dirty} onClick={retry}>Retry AI extraction</button>}</div>}
            <div className="field-grid">{fields.map(([key,label,type='text'])=>{const issues=selected.issues.filter(i=>i.field===key);return <label key={key} className={issues.length?'field-warning':''}>{label}{issues.length>0&&<span className="field-flag"> · Review</span>}<input aria-invalid={issues.length>0} type={type} step={type==='number'?'any':undefined} disabled={approved||busy} value={draft[key]??''} onChange={e=>edit(key,formatValue(e.target.value,type))}/>{issues.map((i,j)=><small className="field-message" key={j}>{i.message}</small>)}</label>})}</div>
            <div className="panel-top"><h3>Line items</h3>{!approved&&<button className="link" disabled={busy} onClick={()=>edit('lineItems',[...(draft.lineItems||[]),{description:'',quantity:null,unitPrice:null,amount:null}])}>＋ Add item</button>}</div>
            <div className="line-scroll"><table><thead><tr>{['Description','Qty','Unit price','Amount',''].map((x,i)=><th key={i}>{x}</th>)}</tr></thead><tbody>{(draft.lineItems||[]).map((line,i)=><tr key={i}>{['description','quantity','unitPrice','amount'].map(k=><td key={k}><input aria-label={'Line '+(i+1)+' '+k} disabled={approved||busy} type={k==='description'?'text':'number'} step="any" value={line?.[k]??''} onChange={e=>editLine(i,k,formatValue(e.target.value,k==='description'?'text':'number'))}/></td>)}<td>{!approved&&<button className="link" disabled={busy} aria-label="Remove item" onClick={()=>edit('lineItems',draft.lineItems.filter((_,j)=>j!==i))}>×</button>}</td></tr>)}</tbody></table></div>
            <h3>Validation checks</h3>{dirty&&<p className="notice">Unsaved edits — save and revalidate before approval.</p>}
            {!selected.issues.length?<div className="check-ok">✓ Automated checks passed. This is not proof that the invoice is valid.</div>:selected.issues.map((issue,i)=><div key={i} className={'issue '+(issue.severity==='BLOCK'?'block':'')}><strong>{issue.field}</strong><span>{issue.message}</span></div>)}
            {(draft.extractionNotes||[]).length>0&&!approved&&<label className="confirm"><input type="checkbox" checked={false} disabled={busy} onChange={()=>edit('extractionNotes',[])}/> I checked the original and resolved all AI extraction notes.</label>}
            {!approved&&<><button className="secondary" disabled={!dirty||busy} onClick={save}>Save corrections & revalidate</button><label className="confirm"><input type="checkbox" checked={confirm} disabled={dirty||busy||selected.status!=='READY'} onChange={e=>setConfirm(e.target.checked)}/> I verified the source document and confirm the data is correct.</label><button className="primary approve" disabled={dirty||busy||!confirm||selected.status!=='READY'} onClick={approve}>Approve invoice record</button></>}
            {approved&&<div className="check-ok">Approved: {new Date(selected.approvedAt).toLocaleString()} · No payment initiated.</div>}
          </section>
        </div>
      </section>}
    </main>
  </div>;
}
createRoot(document.getElementById('root')).render(<App/>);
