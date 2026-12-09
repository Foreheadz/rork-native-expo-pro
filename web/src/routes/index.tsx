import { createFileRoute, Link } from "@tanstack/react-router";

import { SiteShell, SUPPORT_EMAIL } from "@/components/SiteShell";
import { seo } from "@/lib/seo";

export const Route = createFileRoute("/")({
  head: (ctx) =>
    seo(ctx, {
      title: "Foreheadz: the celebrity forehead guessing game",
      description:
        "See just the forehead, name the celebrity. Solo modes, team play, a Daily challenge with a world leaderboard, and your own friends as Foreheadz.",
    }),
  component: Index,
});

const FEATURES = [
  {
    title: "Just the forehead",
    body: "Only the top of a celebrity's face shows. Unlock hints, beat the timer, and pick the right name. Play Infinite, Beat the Clock or the 30-celeb Gauntlet.",
    tint: "#FF006E",
  },
  {
    title: "One Daily for the world",
    body: "A new forehead every day, 8 seconds, one try. Keep your streak alive and see how you rank against players worldwide.",
    tint: "#FBBF24",
  },
  {
    title: "Your friends as Foreheadz",
    body: "Snap a friend, add them to the mix and pass the phone in team mode. Their photo stays on your phone.",
    tint: "#3A86FF",
  },
];

function Index() {
  return (
    <SiteShell>
      <section className="mx-auto max-w-5xl px-6 pb-10 pt-14 text-center sm:pt-24">
        <img
          src="/icon.png"
          alt="Foreheadz app icon"
          className="mx-auto h-28 w-28 rotate-[-6deg] rounded-[30px] shadow-2xl shadow-[#FF006E]/30 transition-transform duration-500 hover:rotate-3 hover:scale-105"
        />
        <h1 className="mx-auto mt-10 max-w-3xl text-5xl font-extrabold leading-[1.02] tracking-tight sm:text-7xl">
          Name the celebrity from just their{" "}
          <span className="bg-gradient-to-r from-[#FF006E] via-[#FB7185] to-[#FBBF24] bg-clip-text text-transparent">
            forehead
          </span>
          .
        </h1>
        <p className="mx-auto mt-6 max-w-xl text-lg text-muted-foreground sm:text-xl">
          The celebrity guessing game for iPhone and Android. Play solo, battle in teams, or take on today's Daily with
          the whole world.
        </p>
        <div className="mt-10 flex flex-wrap justify-center gap-3">
          <Link
            to="/support"
            className="rounded-full bg-primary px-7 py-3.5 font-semibold text-primary-foreground shadow-lg shadow-[#FF006E]/30 transition-transform hover:-translate-y-0.5 active:translate-y-0"
          >
            Get help
          </Link>
          <a
            href={`mailto:${SUPPORT_EMAIL}`}
            className="rounded-full border px-7 py-3.5 font-semibold transition-colors hover:bg-secondary"
          >
            Email us
          </a>
        </div>
      </section>

      <section className="mx-auto grid max-w-5xl gap-4 px-6 sm:grid-cols-3">
        {FEATURES.map((feature) => (
          <div
            key={feature.title}
            className="rounded-3xl border bg-card p-7 transition-transform duration-300 hover:-translate-y-1"
          >
            <div className="mb-5 h-2 w-12 rounded-full" style={{ background: feature.tint }} />
            <h2 className="text-xl font-bold">{feature.title}</h2>
            <p className="mt-2 leading-relaxed text-muted-foreground">{feature.body}</p>
          </div>
        ))}
      </section>

      <section className="mx-auto mt-16 max-w-5xl px-6">
        <div className="rounded-3xl border bg-card/60 p-8 sm:p-10">
          <h2 className="text-2xl font-bold">The fine print, in plain words</h2>
          <p className="mt-3 max-w-2xl text-muted-foreground">
            No accounts. Your friends' photos never leave your phone. Purchases go through the App Store or Google Play.
            Read the details in our{" "}
            <Link to="/privacy" className="text-primary underline underline-offset-4">
              Privacy Policy
            </Link>{" "}
            and{" "}
            <Link to="/terms" className="text-primary underline underline-offset-4">
              Terms of Use
            </Link>
            .
          </p>
        </div>
      </section>
    </SiteShell>
  );
}
