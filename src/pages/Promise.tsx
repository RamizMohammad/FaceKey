import { PageHead } from "../components/PageHead";
import { Shot } from "../components/Device";
import { Reveal } from "../components/Reveal";

const PROMISE = [
  "Your face is processed on your phone. We never receive it.",
  "We never save photos or video of your face.",
  "Your passkeys never leave your phone.",
  "FaceKey has no account, no ads and no tracking of its own.",
  "We don’t sell your data. We don’t have it to sell.",
  "You can delete your face data at any time, in the app.",
  "We will tell you plainly what the app can’t do.",
  "If any of this changes, we will update this page and the privacy policy before the change reaches you.",
];

const NOT_PROMISED = [
  "That a face scan is as secure as your fingerprint or PIN.",
  "That nobody could ever fool it.",
  "That we can recover a passkey. We can’t, because we don’t have a copy.",
];

export function PromisePage() {
  return (
    <>
      <PageHead eyebrow="Commitments" title="Our promise" />
      <div className="wrap promise-wrap">
        <div className="promise-grid">
          <Reveal>
            <section className="promise-card" aria-labelledby="we-promise">
              <h2 id="we-promise">What we promise</h2>
              <ul className="checks">
                {PROMISE.map((t) => (
                  <li key={t}>{t}</li>
                ))}
              </ul>
            </section>
          </Reveal>
          <div>
            <Reveal delay={0.08}>
              <section className="promise-card" aria-labelledby="we-dont-promise">
                <h2 id="we-dont-promise">What we don’t promise</h2>
                <ul className="dashes">
                  {NOT_PROMISED.map((t) => (
                    <li key={t}>{t}</li>
                  ))}
                </ul>
              </section>
            </Reveal>
            <Reveal className="promise-shots" delay={0.14}>
              <Shot name="consent" title="Before the first scan" text="FaceKey asks for your agreement." />
              <Shot name="settings-light" darkVariant="settings-dark" title="Delete face data" text="In Settings, at any time." />
            </Reveal>
          </div>
        </div>
      </div>
    </>
  );
}
