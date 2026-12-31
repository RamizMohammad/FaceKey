/*
 * The FaceKey logo: a white rounded-square face (two eyes and a smile) on a
 * cobalt tile. Redrawn from the original PNG in public/logo/. Decorative where
 * it sits beside the name "FaceKey".
 */
export function Logo({ className }: { className?: string }) {
  return (
    <svg className={className} viewBox="0 0 512 512" aria-hidden="true" focusable="false">
      <rect width="512" height="512" rx="112" fill="#1B45D6" />
      <g transform="translate(41 41) scale(4.3)" fill="#FFFFFF" stroke="#FFFFFF">
        <rect x="3.7" y="3.7" width="92.6" height="92.6" rx="32" fill="none" strokeWidth="7.4" />
        <rect x="29.3" y="37" width="7.4" height="12.4" rx="3.7" stroke="none" />
        <rect x="63.3" y="37" width="7.4" height="12.4" rx="3.7" stroke="none" />
        <path d="M31.5 69.5 Q50 80 68.5 69.5" fill="none" strokeWidth="7.4" strokeLinecap="round" />
      </g>
    </svg>
  );
}
