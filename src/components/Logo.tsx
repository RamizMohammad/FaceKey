/*
 * The FaceKey logo: the outline mark only (a rounded-square face with two eyes
 * and a smile), with no tile behind it. It takes its colour from the text
 * colour around it, so the surrounding CSS decides white or cobalt. Redrawn
 * from the original PNG in public/logo/.
 */
export function Logo({ className }: { className?: string }) {
  return (
    <svg className={className} viewBox="0 0 100 100" aria-hidden="true" focusable="false" fill="currentColor" stroke="currentColor">
      <rect x="3.7" y="3.7" width="92.6" height="92.6" rx="32" fill="none" strokeWidth="7.4" />
      <rect x="29.3" y="37" width="7.4" height="12.4" rx="3.7" stroke="none" />
      <rect x="63.3" y="37" width="7.4" height="12.4" rx="3.7" stroke="none" />
      <path d="M31.5 69.5 Q50 80 68.5 69.5" fill="none" strokeWidth="7.4" strokeLinecap="round" />
    </svg>
  );
}
