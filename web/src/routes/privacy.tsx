import { createFileRoute, Link } from "@tanstack/react-router";

import { EFFECTIVE_DATE, LegalPage, OPERATOR, SUPPORT_EMAIL } from "@/components/SiteShell";
import { seo } from "@/lib/seo";

export const Route = createFileRoute("/privacy")({
  head: (ctx) =>
    seo(ctx, {
      title: "Privacy Policy | Foreheadz",
      description:
        "How Foreheadz handles data: no accounts, friends' photos stay on your phone, a public leaderboard name, ads by Google AdMob and purchases through Apple, Google and RevenueCat.",
    }),
  component: Privacy,
});

function Privacy() {
  const mail = (
    <a href={`mailto:${SUPPORT_EMAIL}`}>{SUPPORT_EMAIL}</a>
  );
  return (
    <LegalPage title="Privacy Policy" intro={<p>Effective {EFFECTIVE_DATE}. Updated December 31, 2026.</p>}>
      <p>
        Foreheadz is a celebrity guessing game for iPhone and Android, made by {OPERATOR} ("we", "us"). This policy explains
        what the app collects, why, and the choices you have. The short version: there are no accounts, your friends'
        photos stay on your phone, and we never sell your data.
      </p>

      <h2>What stays on your phone</h2>
      <ul>
        <li>
          <strong>Your friends' photos.</strong> When you add a custom Forehead, Foreheadz uses your camera or photo
          library to take or pick the picture. The photo is saved only on your device and is never uploaded to us. If
          you choose to share a Foreheadz deck file, it goes directly to whoever you send it to through your phone's
          share sheet, not through our servers.
        </li>
        <li>
          <strong>Game progress and settings</strong>, such as scores, streaks, which cards you've seen, and your
          purchases' unlocked state, are stored on your device.
        </li>
        <li>
          <strong>The daily reminder</strong> is a local notification scheduled by your phone. We don't collect push
          notification tokens.
        </li>
      </ul>

      <h2>What we collect for the world leaderboard</h2>
      <p>When you finish the Daily challenge or a Single Player game, the app sends our server:</p>
      <ul>
        <li>a random player ID created by the app on your device (not your name, email, or a hardware identifier)</li>
        <li>the player name you choose</li>
        <li>your Daily result: whether you got it, your points and your time</li>
        <li>your Single Player result: the game type, your score and how many you got right</li>
        <li>
          your country, worked out by our hosting provider from your internet connection at the moment you submit (we
          don't store your IP address with your scores or use precise location)
        </li>
      </ul>
      <p>
        We use this only to rank players, show streaks, and run the leaderboard. Your player name, country, points and
        time are <strong>shown publicly</strong> to other players, so don't use your real full name if you'd rather not.
        The leaderboard runs on Cloudflare's infrastructure, hosted by Rork. The app also downloads celebrity card images
        from our server; those requests carry no personal information beyond what any web request does.
      </p>

      <h2>Advertising</h2>
      <p>
        The free version shows ads served by <strong>Google AdMob</strong>. AdMob may collect your device's advertising
        identifier, approximate location from your IP address, and information about how you interact with ads, to
        show, measure, and limit ads.
      </p>
      <ul>
        <li>
          On iPhone, Foreheadz asks your permission through Apple's App Tracking Transparency prompt before any
          tracking. If you say no, you'll still see ads, just not personalized ones.
        </li>
        <li>
          In the European Economic Area, the UK and Switzerland, Google's consent message asks for your choices before
          any ad is requested.
        </li>
        <li>
          Buying <strong>Remove Ads</strong> or the Everything Bundle turns ads off.
        </li>
      </ul>
      <p>
        Learn more in{" "}
        <a href="https://policies.google.com/technologies/partner-sites" target="_blank" rel="noreferrer">
          How Google uses information from apps that use its services
        </a>
        . You can also reset or limit your advertising ID in your phone's settings.
      </p>

      <h2>Purchases</h2>
      <p>
        Packs, Remove Ads and the Everything Bundle are processed by Apple (App Store) or Google (Google Play). We never
        see your payment card. To unlock and restore purchases, the app uses <strong>RevenueCat</strong>, which receives
        an anonymous app user ID, your purchase receipts, and basic device information such as model, OS version and
        country. See{" "}
        <a href="https://www.revenuecat.com/privacy" target="_blank" rel="noreferrer">
          RevenueCat's privacy policy
        </a>
        .
      </p>

      <h2>What we don't do</h2>
      <ul>
        <li>We don't ask you to create an account or collect your email, phone number or contacts.</li>
        <li>We don't sell your personal information.</li>
        <li>We don't use analytics or crash-reporting services of our own.</li>
      </ul>

      <h2>How long we keep data</h2>
      <p>
        Leaderboard entries are kept while the leaderboard runs, so rankings and streaks keep working. Everything stored
        only on your phone is removed when you delete the app.
      </p>

      <h2>Your choices and rights</h2>
      <p>
        You can change your player name at any time in the app. To access or delete your leaderboard data, email {mail}{" "}
        with your player name and roughly when you last played, and we'll take care of it. Depending on where you live
        (for example in the EU, UK or California), you may have rights to access, correct, delete or object to the use of
        your data; we'll honor those requests at the same address.
      </p>

      <h2>Children</h2>
      <p>
        Foreheadz is a general-audience game and isn't directed at children under 13. We don't knowingly collect
        personal information from children. If you believe a child has sent us information, email us and we'll delete
        it.
      </p>

      <h2>International transfers</h2>
      <p>
        Our hosting, Google and RevenueCat may process data in the United States and other countries, with the
        safeguards those providers offer.
      </p>

      <h2>Changes</h2>
      <p>
        If this policy changes, we'll update it here and change the effective date above. Material changes will be
        noted in the app or on this page.
      </p>

      <h2>Contact</h2>
      <p>
        {OPERATOR}, {mail}. See also our <Link to="/terms">Terms of Use</Link> and <Link to="/support">Support</Link>{" "}
        page.
      </p>
    </LegalPage>
  );
}
