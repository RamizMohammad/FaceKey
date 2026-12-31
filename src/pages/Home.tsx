import { KineticHeading } from "../components/KineticHeading";
import { HeroPhone } from "../components/HeroPhone";
import { StepStory } from "../components/StepStory";
import { ScreenCarousel } from "../components/ScreenCarousel";
import { Reveal } from "../components/Reveal";

const PAGES = [
  {
    href: "#technical",
    title: "Technical details",
    text: "Requirements, passkeys, the face scan, what is stored, network connections and known limits.",
  },
  {
    href: "#promise",
    title: "Our promise",
    text: "What we promise about your face and your passkeys, and what we don’t promise.",
  },
  {
    href: "#privacy",
    title: "Privacy policy",
    text: "What FaceKey does with your data, how long it is kept and how to delete it.",
  },
];

const FACTS = [
  { title: "Android 14 or later", text: "A front camera and a screen lock." },
  { title: "Runs on your phone", text: "Your face is processed on your phone." },
  { title: "45-minute unlock window", text: "After your fingerprint or PIN." },
  { title: "No account, no ads", text: "And no tracking of its own." },
];

/** Panel 1: the landing. Headline and actions on the left, the app on the right, key facts and the note below. */
export function IntroPanel() {
  return (
    <section className="intro" aria-labelledby="hero-title">
      <div className="wrap intro-grid">
        <div className="intro-text">
          <p className="intro-status">In development. Not on Google Play yet.</p>
          <KineticHeading id="hero-title" text="Sign in with your face when your fingers can’t" highlight={[3, 4]} />
          <p className="lede">
            FaceKey is a passkey provider for Android that unlocks your passkeys with a face scan, on your phone.
          </p>
          <div className="btn-row">
            <a className="btn btn-light" href="#how">
              How it works
            </a>
            <a className="btn btn-quiet" href="#technical">
              Technical details <span aria-hidden="true">→</span>
            </a>
          </div>
          <p className="hero-meta">For Android 14 and later. Made by Loopax Technologies.</p>
        </div>
        <HeroPhone />
      </div>

      <div className="wrap intro-bottom">
        <ul className="facts">
          {FACTS.map((f) => (
            <li key={f.title}>
              <strong>{f.title}</strong>
              <span>{f.text}</span>
            </li>
          ))}
        </ul>
        <div className="intro-note" role="note">
          <p>
            A face scan is less secure than a fingerprint. That is why it only works for a limited time after you use
            your fingerprint or PIN.
          </p>
        </div>
      </div>
    </section>
  );
}

/** Panel 2: how it works, and links to the other pages. */
export function HowPanel() {
  return (
    <>
      <StepStory />

      <section className="section panel-end" aria-labelledby="more-title">
        <div className="wrap">
          <Reveal className="section-head">
            <p className="eyebrow">More about FaceKey</p>
            <h2 id="more-title">Read the details</h2>
          </Reveal>
          <Reveal>
            <ul className="cards">
              {PAGES.map((p) => (
                <li className="card" key={p.href}>
                  <h3>
                    <a href={p.href}>{p.title}</a>
                  </h3>
                  <p>{p.text}</p>
                  <span className="go" aria-hidden="true">
                    Read more <span className="go-arrow">→</span>
                  </span>
                </li>
              ))}
            </ul>
          </Reveal>
        </div>
      </section>
    </>
  );
}

/** Panel 3: the app screens carousel. */
export function InsidePanel() {
  return <ScreenCarousel />;
}
