"""Generate fictional, deterministic invoice fixtures; no external Python packages."""
from pathlib import Path
import json, shutil, subprocess
ROOT=Path(__file__).resolve().parents[1]/'sample-invoices'
ROOT.mkdir(exist_ok=True)
def pdf(path,pages):
    objects=[]
    def obj(content):
        objects.append(content if isinstance(content,bytes) else content.encode('ascii'))
        return len(objects)
    obj('<< /Type /Catalog /Pages 2 0 R >>')
    obj('') # pages tree filled later
    obj('<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>')
    page_refs=[]
    for rows in pages:
        ops=['1 1 1 rg 0 0 595 842 re f','0.10 0.16 0.24 rg']
        for x,y,size,text in rows:
            esc=text.replace('\\','\\\\').replace('(','\\(').replace(')','\\)')
            ops.append(f'BT /F1 {size} Tf {x} {y} Td ({esc}) Tj ET')
        stream='\n'.join(ops).encode('ascii')
        content=obj(b'<< /Length '+str(len(stream)).encode()+b' >>\nstream\n'+stream+b'\nendstream')
        page_refs.append(obj(f'<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 3 0 R >> >> /Contents {content} 0 R >>'))
    objects[1]=f'<< /Type /Pages /Kids [{" ".join(str(n)+" 0 R" for n in page_refs)}] /Count {len(page_refs)} >>'.encode()
    data=b'%PDF-1.4\n'; offsets=[0]
    for i,o in enumerate(objects,1):
        offsets.append(len(data)); data+=f'{i} 0 obj\n'.encode()+o+b'\nendobj\n'
    xref=len(data);data+=f'xref\n0 {len(offsets)}\n0000000000 65535 f \n'.encode()
    for offset in offsets[1:]: data+=f'{offset:010} 00000 n \n'.encode()
    data+=f'trailer\n<< /Size {len(offsets)} /Root 1 0 R >>\nstartxref\n{xref}\n%%EOF\n'.encode()
    path.write_bytes(data)
def rows(vendor,number,items,subtotal,tax,total,date='2026-12-20',due='2027-01-20',title='INVOICE'):
    r=[(45,790,10,'SYNTHETIC TEST DOCUMENT - NOT PAYABLE'),(45,740,30,title),(45,708,17,vendor),(45,680,11,'Bill to: Example City Council'),
        (45,650,11,'Invoice number: '+(number or '')),(45,630,11,'Issue date: '+date),(45,610,11,'Due date: '+due),(45,590,11,'Currency: GBP'),
        (45,548,11,'Description'),(300,548,11,'Qty'),(365,548,11,'Unit price'),(475,548,11,'Amount')]
    for i,(d,q,p,a) in enumerate(items):
        y=522-i*24;r.extend([(45,y,11,d),(300,y,11,str(q)),(365,y,11,f'{p:.2f}'),(475,y,11,f'{a:.2f}')])
    r.extend([(365,390,11,'Subtotal'),(475,390,11,f'{subtotal:.2f}'),(365,365,11,'Tax'),(475,365,11,f'{tax:.2f}'),(365,331,16,'TOTAL'),(475,331,16,f'{total:.2f}'),(45,60,9,'Fictional data for software verification only.')])
    return r
items=[('Office chairs',5,100,500),('Stationery',2,50,100)]
base=rows('Metro Office Supplies','INV-1042',items,600,120,720)
pdf(ROOT/'01-clean.pdf',[base])
shutil.copyfile(ROOT/'01-clean.pdf',ROOT/'02-exact-duplicate.pdf')
pdf(ROOT/'03-duplicate-reformatted.pdf',[rows('Metro Office Supplies','inv 1042',items,600,120,720,title='SUPPLIER TAX INVOICE')])
pdf(ROOT/'04-total-mismatch.pdf',[rows('River Maintenance','RM-302',items,600,120,750)])
pdf(ROOT/'05-missing-number.pdf',[rows('Civic Equipment',None,items,600,120,720)])
pdf(ROOT/'06-date-conflict.pdf',[rows('Park Services','PS-088',items,600,120,720,due='2026-12-01')])
page1=rows('Bridge Repairs','BR-220',[items[0]],600,120,720)
page1=[r for r in page1 if r[1]>400]+[(45,400,12,'Continued on page 2')]
page2=[(45,790,12,'Bridge Repairs - BR-220 - page 2'),(45,748,11,'Stationery'),(300,748,11,'2'),(365,748,11,'50.00'),(475,748,11,'100.00')]+[r for r in rows('Bridge Repairs','BR-220',[],600,120,720) if r[1]<400]
pdf(ROOT/'07-multipage.pdf',[page1,page2])
pdf(ROOT/'08-scan-source.pdf',[rows('Harbour Cleaning','HC-991',[('Cleaning service',3,80,240)],240,48,288)])
# macOS sips rasterizes the PDF. This is a simulated scan, not a real scanner capture.
if shutil.which('sips'):
    result=subprocess.run(['sips','-s','format','jpeg','-s','formatOptions','low','-Z','620',str(ROOT/'08-scan-source.pdf'),'--out',str(ROOT/'08-low-resolution-scan.jpg')],capture_output=True)
    if result.returncode==0:
        subprocess.run(['sips','-r','90',str(ROOT/'08-low-resolution-scan.jpg')],capture_output=True,check=True)
        (ROOT/'08-scan-source.pdf').unlink()
expected=[
 ['01-clean.pdf','Metro Office Supplies','INV-1042',720,'READY'],
 ['02-exact-duplicate.pdf','Metro Office Supplies','INV-1042',720,'DUPLICATE (upload after 01)'],
 ['03-duplicate-reformatted.pdf','Metro Office Supplies','inv 1042',720,'DUPLICATE (upload after 01)'],
 ['04-total-mismatch.pdf','River Maintenance','RM-302',750,'NEEDS_REVIEW'],
 ['05-missing-number.pdf','Civic Equipment',None,720,'NEEDS_REVIEW'],
 ['06-date-conflict.pdf','Park Services','PS-088',720,'NEEDS_REVIEW'],
 ['07-multipage.pdf','Bridge Repairs','BR-220',720,'READY if both lines extracted'],
 ['08-low-resolution-scan.jpg','Harbour Cleaning','HC-991',288,'READY if legible; otherwise NEEDS_REVIEW']
]
(ROOT/'expected.json').write_text(json.dumps([dict(zip(['file','vendorName','invoiceNumber','total','expectedStatus'],x)) for x in expected],indent=2)+'\n')
