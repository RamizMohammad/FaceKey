import { PageHead } from "../components/PageHead";

export function Privacy() {
  return (
    <>
      <PageHead eyebrow="Legal" title="Privacy policy" narrow>
        <p className="muted">
          Effective date: <span className="placeholder">[DATE]</span>
        </p>
      </PageHead>

      <div className="wrap-narrow policy">
        <p>This policy covers FaceKey (com.loopax.facekey), an Android app made by Loopax Technologies.</p>

        <h2>In short</h2>
        <p>
          Your face and your passkeys stay on your phone. Loopax Technologies does not receive them. FaceKey has no
          account, no ads and no analytics of its own. A Google library inside the app sends Google technical data about
          how it performs, but not your face or camera images.
        </p>

        <h2>Camera and face data</h2>
        <p>
          FaceKey uses the front camera only when you set up a face scan or use your face to unlock a passkey. Images
          are processed in memory on your phone and are not saved. From them, FaceKey creates a face template, which is
          a set of numbers describing your face. The template is encrypted and stored only on your phone. It is used
          only to check that you are the person unlocking a passkey. We ask for your agreement before the first scan.
          The face scan is optional.
        </p>

        <h2>Passkeys</h2>
        <p>
          For each passkey, FaceKey keeps the site, your username, your display name, the date it was created and the
          date it was last used. This stays in the app’s private storage on your phone. The private key is held in
          Android Keystore. When you create a passkey, the site receives its public key. When you sign in, the site
          receives a signed response. That site’s own privacy policy covers what it does with them.
        </p>

        <h2>Internet connections</h2>
        <p>FaceKey connects to the internet for these reasons:</p>
        <ul>
          <li>It downloads Google’s list of trusted browsers.</li>
          <li>It reads a public file on the website a passkey belongs to, to check that an app is linked to that site.</li>
          <li>
            The MediaPipe library made by Google, which FaceKey uses to find a face in the camera picture, may contact
            Google. It sends technical data such as device and app information, how often it runs, performance and
            errors. It does not send camera images or face data. Google handles this data under its own privacy policy:{" "}
            <a href="https://policies.google.com/privacy" rel="noreferrer">
              https://policies.google.com/privacy
            </a>
          </li>
        </ul>
        <p>Any server FaceKey connects to can see your IP address, as with any internet connection.</p>

        <h2>Sharing</h2>
        <p>We do not sell or share your personal data. We do not receive your face data or your passkeys.</p>

        <h2>How long data is kept, and how to delete it</h2>
        <p>Data stays on your phone until you delete it.</p>
        <ul>
          <li>Face data: Settings, then Delete face data.</li>
          <li>A passkey: open it, then choose Delete passkey. Remove it from the site’s settings too.</li>
          <li>Everything: uninstall FaceKey. This permanently deletes all its passkeys and your face data.</li>
        </ul>
        <p>FaceKey’s data is not included in Android backups.</p>

        <h2>Permissions</h2>
        <ul>
          <li>Camera: to scan your face.</li>
          <li>Biometric: to ask for your fingerprint or screen lock.</li>
          <li>Internet: for the connections listed above.</li>
        </ul>

        <h2>This website</h2>
        <p>
          This website sets no cookies and uses no analytics. The company that hosts it may keep standard server logs,
          which can include IP addresses.
        </p>

        <h2>Changes</h2>
        <p>If we change this policy, we will update this page and its effective date.</p>

        <h2>Contact</h2>
        <p>
          For questions or requests about your data:{" "}
          <a href="mailto:dev.mohammadramiz@gmail.com">dev.mohammadramiz@gmail.com</a>
        </p>
      </div>
    </>
  );
}
