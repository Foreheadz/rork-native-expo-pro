import { createFileRoute, Link } from "@tanstack/react-router";

import { LegalPage, SUPPORT_EMAIL } from "@/components/SiteShell";
import { seo } from "@/lib/seo";

export const Route = createFileRoute("/support")({
  head: (ctx) =>
    seo(ctx, {
      title: "Support | Foreheadz",
      description: "Get help with Foreheadz on iPhone and Android: purchases, restoring packs, the leaderboard and your friends' photos.",
    }),
  component: Support,
});

const FAQ = [
  {
    q: "I bought a pack but it isn't unlocked.",
    a: "Open the Store in Foreheadz and tap Restore Purchases. Make sure you're signed in to the same Apple ID or Google account you bought with. Still stuck? Email us with the date of purchase.",
  },
  {
    q: "How do I get a refund?",
    a: "Payments are handled by Apple or Google, so refunds come from them. On iPhone, go to reportaproblem.apple.com. On Android, open Google Play, then Payments & subscriptions, then Budget & history.",
  },
  {
    q: "I bought Remove Ads and still see an ad.",
    a: "Tap Restore Purchases in the Store, then restart the app. If an ad still shows, email us.",
  },
  {
    q: "How do I change or remove my leaderboard name?",
    a: "Change it any time from the leaderboard screen. To delete your scores from the world leaderboard, email us with your player name and roughly when you last played.",
  },
  {
    q: "Where do my friends' photos go?",
    a: "Nowhere. Photos you add as custom Foreheadz are saved only on your phone. They leave it only if you share a deck file yourself.",
  },
  {
    q: "How do I stop the daily reminder?",
    a: "Turn off notifications for Foreheadz in your phone's Settings. The reminder is scheduled on your phone; we don't send push notifications.",
  },
];

function Support() {
  return (
    <LegalPage
      title="Support"
      intro={
        <p>
          Need a hand? Email{" "}
          <a className="text-primary underline underline-offset-4" href={`mailto:${SUPPORT_EMAIL}`}>
            {SUPPORT_EMAIL}
          </a>{" "}
          and we'll get back to you, usually within two business days.
        </p>
      }
    >
      <div className="not-prose rounded-3xl border bg-card p-7">
        <h2 className="!mt-0 text-xl font-bold">Help us help you</h2>
        <p className="mt-2">Please include:</p>
        <ul>
          <li>Your phone model and its iOS or Android version</li>
          <li>What happened and what you expected, with a screenshot if you can</li>
          <li>For purchase issues: the item and the date you bought it</li>
        </ul>
      </div>

      <h2>Common questions</h2>
      {FAQ.map((item) => (
        <div key={item.q}>
          <h3>{item.q}</h3>
          <p>{item.a}</p>
        </div>
      ))}

      <h2>Privacy and terms</h2>
      <p>
        Read how Foreheadz handles data in the <Link to="/privacy">Privacy Policy</Link>, and the rules of use in the{" "}
        <Link to="/terms">Terms of Use</Link>.
      </p>
    </LegalPage>
  );
}
