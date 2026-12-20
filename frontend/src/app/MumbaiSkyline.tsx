// Decorative streetscape. The mobile crop keeps the local train and campus in view.
export default function MumbaiSkyline() {
  return (
    <svg className="mumbai-skyline" viewBox="0 0 1040 154" aria-hidden="true"
      stroke="currentColor" strokeWidth="1.55" strokeLinecap="round" strokeLinejoin="round" fill="none">
      <defs>
        <g id="palm">
          <path d="M0 0Q7-36 17-67Q10-48 5 0M17-67Q-3-87-21-64Q-2-75 17-67Q-9-68-10-43Q1-60 17-67Q11-52 19-40Q19-56 17-67Q34-60 39-43Q41-62 17-67Q33-76 53-67Q36-86 17-67Q23-84 38-91Q20-91 17-67Q9-90-7-86Q8-81 17-67Z" />
        </g>
        <g id="arch">
          <path d="M0 0v-16q0-6 6-9 6 3 6 9V0M0-14h12" />
        </g>
        <g id="college-wing" fill="var(--background)">
          <path d="M0 0v-49l11-18h100l11 18V0M-3-49h128M0-45h122M0-31h122M0-28h122" />
          {[5,25,45,65,85,105].map(x => (
            <g key={x} transform={`translate(${x} 0)`}>
              <use href="#arch" />
              <path d="M1-34v-7h10v7zM6-41v7" />
            </g>
          ))}
        </g>
        <g id="carriage" fill="var(--background)">
          <rect width="128" height="34" rx="4" />
          <path d="M2 5h124M0 25h128M0 28h128M4 35h120M33 1v-4h18v4M78 1v-4h18v4" />
          {[6,20,49,63,77,106].map(x => <rect key={x} x={x} y="10" width="10" height="10" rx="1" />)}
          {[34,91].map(x => <path key={x} d={`M${x} 33V8h11v25m-5.5 0V8`} />)}
          <path d="M10 35a4 4 0 0 0 8 0m5 0a4 4 0 0 0 8 0m66 0a4 4 0 0 0 8 0m5 0a4 4 0 0 0 8 0" />
        </g>
      </defs>

      <g opacity=".42" strokeWidth="1.2">
        <circle cx="510" cy="82" r="48" fill="var(--primary-soft)" stroke="none" />
        <path d="M37 137v-33h46V79h35v58m6 0V59h8V47h17v12h8v78m8 0V88h37v49m16 0V72h36v65m8 0V90h42v47m18 0V65h23v72m7 0V53h23v84m5 0V81h42v56m10 0V70h25v67m112 0V80h35v57m147 0V74h43v63m12 0V42h7V30h20v12h6v95m11 0V58h28v79m12 0V87h42v50m9 0V99h37v38" />
        {[0,1,2,3,4,5].map(n => <path key={n} transform={`translate(0 ${n*8})`}
          d="M128 65h25m69 13h28m76-7h15m15-11h15m479-11h24m20 16h20" />)}
      </g>
      <g opacity=".86">
        <path d="M395 32q7-2 11 5 4-7 11-6m17-13q5-1 8 4 3-5 8-4m106 19q6-1 9 4 4-5 9-4" />
        <use href="#palm" transform="translate(74 137) scale(.8)" />
        <use href="#palm" transform="translate(292 137) scale(-.92 .92)" />
        <use href="#palm" transform="translate(797 137) scale(.98)" />
        <use href="#palm" transform="translate(966 137) scale(-.75 .75)" />
        <use href="#college-wing" x="535" y="137" />
        <use href="#college-wing" x="676" y="137" />
        <g fill="var(--background)">
          <path d="M638 137V65h57v72m-61-72 32-16 33 16zm11-6V48h43v11m-39-11q-4-14 17.5-27Q688 34 684 48zm17.5-27V10M641 70h51m-51 28h51m-51 4h51" />
          <path d="M654 137v-18q0-9 12-14 12 5 12 14v18m-33 0v-27m43 27v-27M646 92V75h7v17zm34 0V75h7v17z" />
          <circle cx="666" cy="83" r="8" />
          <path d="M666 78v5l4 2" />
        </g>
        <path d="M101 137V70m-9 4h28m-22 0 14 10m384 53V70m-19 4h28m-11 0-11 10M69 84h469M101 74q98 16 197 0 99 16 198 0M298 74v62M267 98l14-13-21 7 13 6" />
        <use href="#carriage" x="115" y="97" />
        <use href="#carriage" x="246" y="97" />
        <use href="#carriage" x="377" y="97" />
        <path fill="var(--background)" d="M505 98h9q9 0 12 9l8 21-5 4h-24zm6 9h14l5 12h-19zm1 18h7" />
        <path d="M7 137h1026M90 142h467m8 0h32m134 0h117m12 0h44m-598 6h144" />
      </g>
    </svg>
  );
}
