import { DataTable } from "../components/DataTable";
import { Shot } from "../components/Device";
import { Reveal } from "../components/Reveal";
import { PageHead } from "../components/PageHead";
import { Toc } from "../components/Toc";

const TOC: [string, string][] = [
  ["requirements", "Requirements"],
  ["passkeys", "Passkeys"],
  ["face-accepted", "When your face is accepted"],
  ["face-scan", "Face scan"],
  ["stored", "What is stored on the phone"],
  ["who-can-ask", "Which apps and sites can ask for a passkey"],
  ["network", "Network connections"],
  ["components", "Open components"],
  ["limits", "Known limits"],
];

export function Technical() {
  return (
    <>
      <PageHead eyebrow="Reference" title="Technical details">
        <p className="lede">FaceKey 0.1.0 (com.loopax.facekey). In development. Not on Google Play yet.</p>
      </PageHead>

      <div className="wrap doc">
        <Toc items={TOC} />

        <div className="doc-body">
          <section aria-labelledby="requirements">
            <h2 id="requirements">Requirements</h2>
            <p>Android 14 (API 34) or later, a front camera, and a screen lock.</p>
          </section>

          <section aria-labelledby="passkeys">
            <h2 id="passkeys">Passkeys</h2>
            <DataTable
              caption="Passkeys"
              head={["Item", "Detail"]}
              rows={[
                ["Standard", "WebAuthn passkeys through Android Credential Manager"],
                ["Algorithm", "ES256"],
                ["Private keys", "Created in Android Keystore, in StrongBox where the phone has it. They cannot be exported"],
                ["Attestation", "None"],
                ["Sync and backup", "None. Passkeys stay on the phone that created them"],
              ]}
            />
          </section>

          <section aria-labelledby="face-accepted">
            <h2 id="face-accepted">When your face is accepted</h2>
            <DataTable
              caption="When your face is accepted"
              head={["Rule", "Detail"]}
              rows={[
                ["Unlock window", "Starts after a fingerprint or PIN. 45 minutes by default; can be 15, 30, 45, 60 or 120"],
                ["Face success", "Does not extend the window"],
                ["Failed tries", "Three in a row end the window"],
                ["Restart", "Ends the window"],
                ["No screen lock", "Face unlock is off"],
                ["Lock now", "Ends the window at any time"],
              ]}
            />
            <p>
              FaceKey itself enforces these rules. The passkey’s Keystore key is not tied to Android’s own fingerprint
              check, because that would stop a face scan from unlocking it.
            </p>
            <Reveal className="shots">
              <Shot name="miss" title="A missed match" text="The ring turns red and shows how many tries are left." />
              <Shot name="paused" title="Face unlock is paused" text="After three misses, only a fingerprint or PIN turns it back on." />
            </Reveal>
          </section>

          <section aria-labelledby="face-scan">
            <h2 id="face-scan">Face scan</h2>
            <ol className="plain">
              <li>Look straight at the camera.</li>
              <li>Move your head in a circle. FaceKey compares your face from several angles with the saved scan.</li>
              <li>Look straight again. A separate check estimates whether it is seeing a real face or a photo or screen.</li>
            </ol>
            <p>
              The scan pauses if it is too dark, or if the phone is too near, too far or at the wrong angle. All of
              this runs on the phone.
            </p>
            <Reveal className="shots shots-4">
              <Shot name="scan-look" title="Look straight" />
              <Shot name="scan-circle" title="Move in a circle" />
              <Shot name="scan-saved" title="Scan saved" />
              <Shot name="light-dark" title="Too dark" />
            </Reveal>
          </section>

          <section aria-labelledby="stored">
            <h2 id="stored">What is stored on the phone</h2>
            <DataTable
              caption="What is stored on the phone"
              head={["Data", "How it is stored"]}
              rows={[
                ["Face template: numbers that describe your face, not photos", "Encrypted with AES-256-GCM, using a key held in Android Keystore"],
                ["Passkey private keys", "Android Keystore"],
                ["Passkey list: site, username, display name, date created, date last used", "The app’s private storage"],
                ["Your settings", "The app’s private storage"],
              ]}
            />
            <p>App data is excluded from Android backup and from transfer to a new phone.</p>
            <Reveal className="shots">
              <Shot name="passkeys" title="Passkey list" />
              <Shot name="passkey-detail" title="One passkey" text="Created, last used, and stored only on this phone." />
            </Reveal>
          </section>

          <section aria-labelledby="who-can-ask">
            <h2 id="who-can-ask">Which apps and sites can ask for a passkey</h2>
            <ul className="plain">
              <li>Browsers must be on Google’s published list of trusted browsers.</li>
              <li>Other apps must be named in the website’s own assetlinks.json file.</li>
            </ul>
          </section>

          <section aria-labelledby="network">
            <h2 id="network">Network connections</h2>
            <DataTable
              caption="Network connections"
              head={["Connects to", "Why", "What is sent"]}
              rows={[
                ["Google", "To download the list of trusted browsers", "A normal web request"],
                ["The website a passkey belongs to", "To check that an app is linked to that site", "A normal web request for its public assetlinks.json file"],
                ["Google, through the MediaPipe library", "Google’s library reports how it is performing", "Technical usage and performance data. Never camera images or your face"],
              ]}
            />
            <p>A normal web request shows your IP address to the server that receives it.</p>
          </section>

          <section aria-labelledby="components">
            <h2 id="components">Open components</h2>
            <DataTable
              caption="Open components"
              head={["Component", "Used for", "Licence"]}
              rows={[
                ["MediaPipe Face Landmarker", "Finding the face and its angle", "Apache 2.0"],
                ["MobileFaceNet", "Comparing faces", "MIT"],
                ["MiniFASNet (Silent-Face-Anti-Spoofing)", "Telling a real face from a photo or screen", "Apache 2.0"],
                ["Inter and Inter Tight", "Fonts", "SIL Open Font License"],
              ]}
            />
          </section>

          <section aria-labelledby="limits">
            <h2 id="limits">Known limits</h2>
            <ul className="plain">
              <li>
                Face unlock is less secure than a fingerprint. It is not the same as Face ID, which uses a depth sensor;
                FaceKey uses the ordinary front camera.
              </li>
              <li>The photo and screen check can make mistakes. It is not designed to stop masks.</li>
              <li>A close relative or someone who looks very like you may be able to pass.</li>
              <li>If you lose the phone or uninstall FaceKey, its passkeys are gone. Keep a second way to sign in to every site.</li>
              <li>You cannot use a FaceKey passkey to sign in on another device with a QR code.</li>
              <li>FaceKey has not been independently audited or certified.</li>
            </ul>
          </section>
        </div>
      </div>
    </>
  );
}
