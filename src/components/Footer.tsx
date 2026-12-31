import { Logo } from "./Logo";

export function Footer() {
  return (
    <footer className="site-footer">
      <div className="wrap footer-row">
        <p className="footer-brand">
          <Logo />
          <span>
            <strong>FaceKey</strong> by{" "}
            <a href="https://loopax.online" target="_blank" rel="noopener">
              Loopax Technologies
            </a>
          </span>
        </p>
        <div className="footer-links">
          <p>
            Contact: <a href="mailto:dev.mohammadramiz@gmail.com">dev.mohammadramiz@gmail.com</a>
          </p>
          <p>
            <a href="/technical/">Technical details</a>
          </p>
          <p>
            <a href="/promise/">Our promise</a>
          </p>
          <p>
            <a href="/privacy/">Privacy policy</a>
          </p>
          <p>
            <a href="https://mohammadramiz.in" target="_blank" rel="noopener">
              Mohammad Ramiz
            </a>
          </p>
        </div>
      </div>
      <div className="wrap">
        <svg className="wordmark" viewBox="0 0 1000 238" aria-hidden="true" focusable="false">
          <text x="-11.9" y="184" fontSize="253">
            FaceKey
          </text>
        </svg>
      </div>
    </footer>
  );
}
