export function GopaluhLogo({ size = 48, className = '' }: { size?: number; className?: string }) {
  return (
    <svg className={className} width={size} height={size} viewBox="0 0 108 108" fill="none" aria-hidden="true">
      <path d="M79 30A34 34 0 1 0 84 69" stroke="currentColor" strokeWidth="5" strokeLinecap="round" />
      <path d="M73 45H55L42 58l12 12h17l11-11H61" stroke="currentColor" strokeWidth="5" strokeLinecap="round" strokeLinejoin="round" />
      <path d="M35 32l8-5M77 80l7-7" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" />
      <circle cx="81" cy="34" r="3" fill="currentColor" />
    </svg>
  );
}
