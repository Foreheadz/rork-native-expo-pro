import { createFileRoute, Link } from "@tanstack/react-router";

import { EFFECTIVE_DATE, LegalPage, OPERATOR, SUPPORT_EMAIL } from "@/components/SiteShell";
import { seo } from "@/lib/seo";

export const Route = createFileRoute("/terms")({
  head: (ctx) =>
    seo(ctx, {
      title: "Terms of Use | Foreheadz",
      description: "The terms for playing Foreheadz, buying packs, and using the world leaderboard.",
    }),
  component: Terms,
});

function Terms() {
  return (
    <LegalPage title="Terms of Use" intro={<p>Effective {EFFECTIVE_DATE}</p>}>
      <p>
        These terms apply to the Foreheadz app for iPhone and Android, made by {OPERATOR}. By downloading or playing
        Foreheadz, you agree to them. If you got the app from the App Store, Apple's{" "}
        <a href="https://www.apple.com/legal/internet-services/itunes/dev/stdeula/" target="_blank" rel="noreferrer">
          Standard End User License Agreement
        </a>{" "}
        also applies; if these terms conflict with it, Apple's agreement wins for App Store users.
      </p>

      <h2>Using the app</h2>
      <p>
        We grant you a personal, non-transferable, revocable license to use Foreheadz on devices you own or control,
        for your own entertainment. Don't copy, resell, reverse engineer or misuse the app or its servers, and don't
        interfere with other players.
      </p>

      <h2>Celebrity content</h2>
      <p>
        The cards in Foreheadz are illustrated caricatures of well-known people, made for a guessing game. They are not
        photographs, and no person shown is affiliated with, sponsors or endorses Foreheadz. Names and likenesses
        belong to their respective owners. If you represent someone shown and want a card changed or removed, email{" "}
        <a href={`mailto:${SUPPORT_EMAIL}`}>{SUPPORT_EMAIL}</a>.
      </p>

      <h2>Purchases</h2>
      <ul>
        <li>
          Packs, Remove Ads and the Everything Bundle are one-time, non-consumable purchases. There are no
          subscriptions.
        </li>
        <li>
          Prices are shown in the app before you buy. Payment is charged to your Apple ID or Google account at
          confirmation.
        </li>
        <li>You can restore purchases on another device signed in to the same account with Restore Purchases.</li>
        <li>
          Refunds are handled by Apple or Google under their policies. See <Link to="/support">Support</Link> for how
          to ask.
        </li>
        <li>
          Packs unlock the cards listed in the app. We may improve or refresh cards over time, including replacing a
          card, but a paid pack will keep its theme.
        </li>
      </ul>

      <h2>Your photos and names</h2>
      <p>
        Only add photos of people who are happy to be in your deck. Player names on the world leaderboard must not be
        offensive, impersonate someone, or include personal information about others. We may remove names or scores
        that break these rules or look like cheating.
      </p>

      <h2>Ads</h2>
      <p>The free version shows ads from third parties. We're not responsible for the content of those ads.</p>

      <h2>Disclaimers</h2>
      <p>
        Foreheadz is provided "as is", without warranties of any kind, to the extent the law allows. The leaderboard and
        daily challenge may change, pause or end. To the extent the law allows, our total liability for any claim about
        the app is limited to the amount you paid us for it in the 12 months before the claim.
      </p>

      <h2>Changes</h2>
      <p>
        We may update these terms. When we do, we'll change the effective date above. Continuing to play after a change
        means you accept the new terms.
      </p>

      <h2>Contact</h2>
      <p>
        Questions? Email <a href={`mailto:${SUPPORT_EMAIL}`}>{SUPPORT_EMAIL}</a>. Our{" "}
        <Link to="/privacy">Privacy Policy</Link> explains how we handle data.
      </p>
    </LegalPage>
  );
}
