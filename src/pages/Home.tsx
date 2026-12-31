import { KineticHeading } from "../components/KineticHeading";
import { IntroRow } from "../components/IntroRow";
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

/** Panel 1: the intro. Text on the left, the app screens lined up on the right. */
export function IntroPanel() {
  return (
    <section className="intro" aria-labelledby="hero-title">
      <div className="wrap intro-grid">
        <div className="intro-text">
          <span className="pill pill-on-cobalt">In development. Not on Google Play yet.</span>
          <KineticHeading id="hero-title" text="Sign in with your face when your fingers can’t" />
          <p className="lede">
            FaceKey is a passkey provider for Android that unlocks your passkeys with a face scan, on your phone.
          </p>
          <div className="btn-row">
            <a className="btn btn-light" href="#how">
              How it works
            </a>
            <a className="btn btn-ghost-light" href="#technical">
              Technical details
            </a>
          </div>
          <p className="hero-meta">For Android 14 and later. Made by Loopax Technologies.</p>
        </div>
        <IntroRow />
      </div>
    </section>
  );
}

/** Panel 2: how it works, the note, and links to the other pages. */
export function HowPanel() {
  return (
    <>
      <StepStory />

      <div className="wrap note-wrap">
        <Reveal>
          <div className="note" role="note">
            <p>
              A face scan is less secure than a fingerprint. That is why it only works for a limited time after you use
              your fingerprint or PIN.
            </p>
          </div>
        </Reveal>
      </div>

      <section className="section" aria-labelledby="more-title">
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
                    Read more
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
