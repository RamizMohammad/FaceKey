import type { ReactNode } from "react";

export function PageHead({ eyebrow, title, narrow, children }: { eyebrow: string; title: string; narrow?: boolean; children?: ReactNode }) {
  return (
    <div className="page-head">
      <div className={narrow ? "wrap-narrow" : "wrap"}>
        <p className="eyebrow">{eyebrow}</p>
        <h1>{title}</h1>
        {children}
      </div>
    </div>
  );
}
