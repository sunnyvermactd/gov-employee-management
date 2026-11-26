(() => {'use strict';const tabs=[...document.querySelectorAll('.category-tab')],cards=[...document.querySelectorAll('.resource-card')],count=document.getElementById('resourceCount'),empty=document.getElementById('emptyResources'),intro=document.getElementById('resourceTabIntro');const intros={QUICK_LINK:'Quick access to commonly used government portals.',EMPLOYEE:'Employee services and official HRMS resources.',DEPARTMENT:'Government department websites and online services.',DOWNLOAD:'Downloadable forms, circulars and supporting documents.'};function choose(category){tabs.forEach(t=>{const active=t.dataset.category===category;t.classList.toggle('active',active);t.setAttribute('aria-selected',String(active))});let visible=0;cards.forEach(card=>{const show=card.dataset.category===category;card.hidden=!show;if(show)visible++});empty.hidden=visible!==0;count.textContent=visible+' link'+(visible===1?'':'s');intro.textContent=intros[category]||'';}tabs.forEach(tab=>tab.addEventListener('click',()=>choose(tab.dataset.category)));choose('QUICK_LINK');
// Choose a representative service icon for each existing link without requiring a logo upload.
// Authenticated Super Admin logo uploads always take precedence over these fallbacks.
const iconMappings=[
  [/digilocker|digital locker/i,'bi-file-earmark-lock2-fill','#6d39db'],
  [/eoffice|e-office|office automation/i,'bi-folder-symlink-fill','#0073ce'],
  [/gst|tax|revenue/i,'bi-receipt-cutoff','#0075b0'],
  [/finance|treasury|budget|payroll/i,'bi-cash-coin','#a06b10'],
  [/personnel|employee|hrms|human resource|service book/i,'bi-person-vcard-fill','#1856bb'],
  [/leave|holiday|vacation/i,'bi-calendar2-check-fill','#714ad3'],
  [/transfer|posting/i,'bi-arrow-left-right','#0c8275'],
  [/government e.marketplace|gem portal|procurement/i,'bi-bag-check-fill','#c6740f'],
  [/training|learning|capacity|course/i,'bi-mortarboard-fill','#0f7a90'],
  [/aadhaar|identity|uidai/i,'bi-person-badge-fill','#106fbd'],
  [/pension|retirement|nps/i,'bi-piggy-bank-fill','#93601c'],
  [/certificate|document|form|download/i,'bi-file-earmark-arrow-down-fill','#6b50c7'],
  [/police|security|verification/i,'bi-shield-check','#156798'],
  [/health|medical/i,'bi-heart-pulse-fill','#b8326b'],
  [/education|school|university/i,'bi-book-fill','#2554ac'],
  [/circular|notification|notice|announcement/i,'bi-megaphone-fill','#b74c36'],
  [/grievance|support|helpdesk|complaint/i,'bi-headset','#158b91'],
  [/district|assam|department|office/i,'bi-bank2','#1757a4']
];
cards.forEach(card=>{const icon=card.querySelector('.resource-auto-icon');if(!icon)return;const name=card.dataset.name||'';const match=iconMappings.find(([rx])=>rx.test(name));if(match){icon.className='bi '+match[1]+' resource-auto-icon';icon.style.color=match[2]};});document.getElementById('viewDownloads')?.addEventListener('click',()=>{choose('DOWNLOAD');document.getElementById('portal-resources')?.scrollIntoView({behavior:'smooth'})});const toggle=document.getElementById('menuToggle');toggle?.addEventListener('click',()=>{const open=document.getElementById('primaryNav').classList.toggle('open');toggle.setAttribute('aria-expanded',String(open))});document.querySelectorAll('.primary-nav a').forEach(a=>a.addEventListener('click',()=>{document.getElementById('primaryNav').classList.remove('open');toggle?.setAttribute('aria-expanded','false')}));const track=document.getElementById('tickerTrack'),pause=document.getElementById('tickerPause');pause?.addEventListener('click',()=>{const paused=track.classList.toggle('paused');pause.innerHTML=paused?'<i class="bi bi-play-fill"></i>':'<i class="bi bi-pause-fill"></i>';pause.setAttribute('aria-label',paused?'Resume latest updates':'Pause latest updates')});let scale=100;document.querySelectorAll('[data-font]').forEach(button=>button.addEventListener('click',()=>{const n=Number(button.dataset.font);scale=n===0?100:Math.max(85,Math.min(125,scale+n*10));document.documentElement.style.setProperty('--font-scale',(scale/100).toString())}));document.getElementById('contrastToggle')?.addEventListener('click',()=>document.body.classList.toggle('contrast'));})();