import { KineticHeading } from "../components/KineticHeading";
import { TickRingStage } from "../components/TickRingStage";
import { Shot } from "../components/Device";
import { Reveal } from "../components/Reveal";

const STEPS = [
  { text: "Choose FaceKey as a passkey provider in Android settings.", screen: "onboarding" },
  { text: "Scan your face: look straight, then move your head once around in a circle.", screen: "scan-circle" },
  {
    text: "Use your fingerprint or PIN once. For the next 45 minutes, your face can unlock your passkeys.",
    screen: "scan-saved",
  },
];

const PAGES = [
  {
    href: "/technical/",
    title: "Technical details",
    text: "Requirements, passkeys, the face scan, what is stored, network connections and known limits.",
  },
  {
    href: "/promise/",
    title: "Our promise",
    text: "What we promise about your face and your passkeys, and what we don’t promise.",
  },
  {
    href: "/privacy/",
    title: "Privacy policy",
    text: "What FaceKey does with your data, how long it is kept and how to delete it.",
  },
];

export function Home() {
  return (
    <>
      <section className="hero" aria-labelledby="hero-title">
        <div className="wrap hero-grid">
          <div className="hero-text">
            <span className="pill pill-on-cobalt">In development. Not on Google Play yet.</span>
            <KineticHeading id="hero-title" text="Sign in with your face when your fingers can’t" />
            <p className="lede">
              FaceKey is a passkey provider for Android that unlocks your passkeys with a face scan, on your phone.
            </p>
            <div className="btn-row">
              <a className="btn btn-light" href="#how-it-works">
                How it works
              </a>
              <a className="btn btn-ghost-light" href="/technical/">
                Technical details
              </a>
            </div>
            <p className="hero-meta">For Android 14 and later. Made by Loopax Technologies.</p>
          </div>
          <TickRingStage>
            <Shot name="home" className="hero-shot" eager />
          </TickRingStage>
        </div>
      </section>

      <section className="section" id="how-it-works" aria-labelledby="how-title">
        <div className="wrap">
          <Reveal className="section-head">
            <p className="eyebrow">How it works</p>
            <h2 id="how-title">Three steps</h2>
          </Reveal>
          <ol className="steps">
            {STEPS.map((s, i) => (
              <li className="step" key={s.screen}>
                <Reveal delay={i * 0.08} className="step-inner">
                  <div className="step-text">
                    <span className="step-num" aria-hidden="true">
                      {i + 1}
                    </span>
                    <p>{s.text}</p>
                  </div>
                  <div className="step-shot">
                    <Shot name={s.screen} className="" tilt={false} />
                  </div>
                </Reveal>
              </li>
            ))}
          </ol>

          <Reveal>
            <div className="note" role="note">
              <p>
                A face scan is less secure than a fingerprint. That is why it only works for a limited time after you
                use your fingerprint or PIN.
              </p>
            </div>
          </Reveal>
        </div>
      </section>

      <section className="section section-tint" aria-labelledby="inside-title">
        <div className="wrap">
          <Reveal className="section-head">
            <p className="eyebrow">Inside the app</p>
            <h2 id="inside-title">Signing in, and your passkeys</h2>
          </Reveal>
          <div className="gallery">
            <Reveal delay={0}>
              <Shot name="signin-circle" title="Move your head in a slow circle" text="The site is named at the top. Use PIN is always there." />
            </Reveal>
            <Reveal delay={0.06}>
              <Shot name="signin-done" title="You’re signed in" text="A green ring means it matched." />
            </Reveal>
            <Reveal delay={0.12}>
              <Shot name="passkeys" title="Passkeys" text="Passkeys stay on the phone that created them." />
            </Reveal>
            <Reveal delay={0.18}>
              <Shot name="settings-light" darkVariant="settings-dark" title="Settings" text="Face unlock, theme and app settings." />
            </Reveal>
          </div>
        </div>
      </section>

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
