/* Run: node tests/qa/test-character-limits.cjs
   Validates typing, spaces, paste/autofill fallback, counters, submit, and old records.
 */
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');
const root = path.resolve(__dirname, '../..');
const js = fs.readFileSync(path.join(root, 'src/main/resources/static/js/character-limits.js'), 'utf8');
const fields = [
  ['qualifications.html', 'qualificationName', 30, 'Qualification Name'],
  ['qualifications.html', 'qualificationType', 25, 'Qualification Type'],
  ['qualifications.html', 'specialization', 25, 'Specialization'],
  ['qualifications.html', 'boardUniversity', 50, 'Board / University'],
  ['qualifications.html', 'grade', 5, 'Grade'],
  ['qualifications.html', 'rollNumber', 15, 'Roll Number'],
  ['training-skills.html', 'trainingName', 30, 'Training Name'],
  ['training-skills.html', 'trainingType', 25, 'Training Type'],
  ['training-skills.html', 'trainingInstitute', 50, 'Training Institute / Provider'],
  ['training-skills.html', 'certificateNumber', 20, 'Certificate Number']
];
class MockForm {
  constructor() { this.listeners = new Map(); }
  addEventListener(event, fn) {this.listeners.set(event, [...(this.listeners.get(event)||[]),fn]);}
  emit(event) {const e = {defaultPrevented:false,preventDefault(){this.defaultPrevented=true;}};
    for (const fn of this.listeners.get(event)||[]) fn(e); return e;}
}
class MockInput {
  constructor(max,label,value='') {
    this.value=value; this.dataset={maxChars:String(max)}; this.label=label;
    this.form = new MockForm(); this.listeners = new Map(); this.selectionStart=this.selectionEnd=value.length;
    this.classList={toggle(){}}; this.validityMessage='';
  }
  closest() { return {querySelector:()=>({textContent:this.label})}; }
  insertAdjacentElement(where,el) {this.hint=el;}
  setAttribute(k,v){this[k]=v;}
  getAttribute(){return null;}
  setCustomValidity(s){this.validityMessage=s;}
  addEventListener(e,fn){this.listeners.set(e,[...(this.listeners.get(e)||[]),fn]);}
  setSelectionRange(a,b){this.selectionStart=a;this.selectionEnd=b;}
  focus(){this.focused=true;}
  emit(type,extras={}) {
    const e={isComposing:false,inputType:'insertText',data:'',cancelable:true,
      defaultPrevented:false,preventDefault(){this.defaultPrevented=true;},...extras};
    for(const fn of this.listeners.get(type)||[])fn(e);
    return e;
  }
}
function setup(inputs) {
  const document={querySelectorAll:()=>inputs,createElement:()=>({setAttribute(){},className:'',textContent:''})};
  vm.runInNewContext(js,{document,queueMicrotask:fn=>fn()}, {filename:'character-limits.js'});
}
const inputs=fields.map(([, , max,label])=>new MockInput(max,label));
setup(inputs);
for(let i=0;i<fields.length;i++) {
  const [page,field,max,label]=fields[i];
  const html=fs.readFileSync(path.join(root,'src/main/resources/templates/employee/wizard',page),'utf8');
  const inputTag=html.match(new RegExp('<input\\b[^>]*th:field="\\*\\{'+field+'\\}"[^>]*>'))?.[0];
  assert.ok(inputTag, `HTML input missing: ${label}`);
  assert.match(inputTag,new RegExp('maxlength="'+max+'"'),`${label}: native maxlength`);
  assert.match(inputTag,new RegExp('data-max-chars="'+max+'"'),`${label}: JS limit`);
  assert.doesNotMatch(inputTag,/data-max-words/,`${label}: obsolete word limit`);
  assert.match(html,/character-limits\.js/,`${page}: new script loaded`);
  const input=inputs[i];
  input.value='a'.repeat(max);
  input.emit('input');
  assert.equal(input.validityMessage,'', `${label}: exact character limit valid`);
  assert.equal(input.hint.textContent,`${max} / ${max} characters`);
  input.selectionStart=input.selectionEnd=input.value.length;
  assert.equal(input.emit('beforeinput',{data:'b'}).defaultPrevented,true,`${label}: must block next keystroke`);
  assert.match(input.hint.textContent,new RegExp(`maximum ${max} characters`));
  const saved=input.value;
  input.value+='z'; // Simulates autofill or paste bypassing native maxlength.
  input.emit('input');
  assert.equal(input.value,saved,`${label}: overflow must be reverted`);
  input.value=''; input.emit('input');
  const valid='x'.repeat(max - 2)+' y'; // includes whitespace
  assert.equal(valid.length,max);
  input.value=valid; input.emit('input');
  assert.equal(input.validityMessage,'',`${label}: whitespace within count accepted`);
  input.selectionStart=input.selectionEnd=input.value.length;
  assert.equal(input.emit('beforeinput',{data:' a'}).defaultPrevented,true,`${label}: space counts`);
  assert.equal(input.form.emit('submit').defaultPrevented,false,`${label}: valid submit`);
  // All text, even lots of separate words, counts against one total character budget.
  const separated=Array.from({length:max+1},()=> 'a').join(' ');
  input.value=separated; input.emit('input');
  assert.equal(input.value,valid,`${label}: paste exceeding total characters blocked`);
}
const original = new MockInput(30,'Qualification Name', 'too long '.repeat(5));
setup([original]);
assert.ok(original.value.length>30);
assert.match(original.validityMessage,/30 characters/);
assert.equal(original.form.emit('submit').defaultPrevented,true,'legacy value must not save untouched');
original.value='corrected'; original.emit('input');
assert.equal(original.form.emit('submit').defaultPrevented,false,'legacy value can be corrected');
assert.match(fs.readFileSync(path.join(root,'src/main/java/com/gov/ems/validation/EmployeeProfileBusinessValidationService.java'),'utf8'),/validateMax\(r\.getGrade\(\), 5, "Grade"\)/);
console.log('PASS: all 10 character limits enforce native maxlength, typing, paste/autofill, spaces, counters and submission.');
