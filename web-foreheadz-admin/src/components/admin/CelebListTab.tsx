import { useMemo, useState } from "react";
import { useInfiniteQuery, useQuery } from "@tanstack/react-query";
import { Inbox, Library, RefreshCw, Search } from "lucide-react";

import { useAdmin } from "@/hooks/useAdmin";
import type { Celeb } from "@/lib/backend";
import { CelebEditor } from "./CelebEditor";
import { CelebGrid, GridSkeleton } from "./CelebGrid";

type Props = { status: "pending" | "approved"; onGoAdd: () => void };

const PAGE_SIZE = 60;

/** Pending review grid or approved Library, both opening the editor panel. */
export function CelebListTab({ status, onGoAdd }: Props) {
  const { api } = useAdmin();
  const [search, setSearch] = useState<string>("");
  const [filter, setFilter] = useState<"all" | "live" | "hidden">("all");
  const [selected, setSelected] = useState<Celeb | null>(null);
  const searching = search.trim().length > 0;

  // Paged browsing; when a search query is active we load everything and filter locally.
  const pages = useInfiniteQuery({
    queryKey: ["celebs", status],
    queryFn: ({ pageParam }) =>
      api<{ celebs: Celeb[]; total: number }>(`/admin/celebs?status=${status}&limit=${PAGE_SIZE}&offset=${pageParam}`),
    initialPageParam: 0,
    getNextPageParam: (last, allPages) => {
      const loaded = allPages.reduce((n, p) => n + p.celebs.length, 0);
      return loaded < last.total ? loaded : undefined;
    },
    refetchInterval: status === "pending" ? 15_000 : false,
  });

  const everything = useQuery({
    queryKey: ["celebs", status, "search"],
    queryFn: () => api<{ celebs: Celeb[]; total: number }>(`/admin/celebs?status=${status}&limit=2000&offset=0`),
    enabled: searching,
  });

  const celebs = useMemo(() => {
    const all = searching ? (everything.data?.celebs ?? []) : (pages.data?.pages.flatMap((p) => p.celebs) ?? []);
    const q = search.trim().toLowerCase();
    return all.filter((c) => {
      if (q && !c.name.toLowerCase().includes(q)) return false;
      if (status === "approved" && filter === "live" && !c.inGame) return false;
      if (status === "approved" && filter === "hidden" && c.inGame) return false;
      return true;
    });
  }, [pages.data, everything.data, search, filter, status, searching]);

  const totalCount = searching ? (everything.data?.celebs.length ?? 0) : (pages.data?.pages[0]?.total ?? 0);
  const loadedCount = pages.data?.pages.reduce((n, p) => n + p.celebs.length, 0) ?? 0;
  const isPending = status === "pending";

  return (
    <div>
      <div className="mb-6 flex flex-wrap items-center gap-3">
        <div>
          <h2 className="font-display text-2xl font-black">{isPending ? "Pending review" : "Library"}</h2>
          <p className="text-sm text-muted-foreground">
            {isPending
              ? "Tune the mask, check the hints, then approve."
              : "Everything you've approved. Players get changes on their next app launch."}
          </p>
        </div>
        <div className="ml-auto flex flex-wrap items-center gap-2">
          {!isPending && (
            <div className="flex rounded-xl border border-white/10 bg-white/[0.03] p-1">
              {(["all", "live", "hidden"] as const).map((f) => (
                <button
                  key={f}
                  type="button"
                  onClick={() => setFilter(f)}
                  className={`rounded-lg px-3 py-1 text-xs font-semibold capitalize transition ${filter === f ? "bg-primary/25 text-white" : "text-white/50 hover:text-white"}`}
                >
                  {f}
                </button>
              ))}
            </div>
          )}
          <div className="relative">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-white/35" />
            <input
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Search"
              className="h-9 w-48 rounded-xl border border-white/10 bg-black/30 pl-9 pr-3 text-sm outline-none focus:border-primary"
            />
          </div>
          <button type="button" onClick={() => void pages.refetch()} className="chip-btn" aria-label="Refresh">
            <RefreshCw className={`h-3.5 w-3.5 ${pages.isFetching ? "animate-spin" : ""}`} />
          </button>
        </div>
      </div>

      {searching && everything.isLoading ? (
        <GridSkeleton />
      ) : (searching ? everything.isError : pages.isError) ? (
        <div className="glass rounded-[28px] p-10 text-center">
          <p className="font-semibold">Couldn't load celebrities</p>
          <p className="mt-1 text-sm text-muted-foreground">{((searching ? everything.error : pages.error) as Error).message}</p>
          <button type="button" onClick={() => void (searching ? everything.refetch() : pages.refetch())} className="arcade-btn mt-5">
            Try again
          </button>
        </div>
      ) : celebs.length === 0 ? (
        <div className="glass flex flex-col items-center rounded-[28px] px-6 py-20 text-center">
          <div className="flex h-16 w-16 items-center justify-center rounded-3xl bg-white/5">
            {isPending ? <Inbox className="h-7 w-7 text-white/40" /> : <Library className="h-7 w-7 text-white/40" />}
          </div>
          <p className="mt-4 font-display text-lg font-bold">
            {totalCount > 0 ? "No matches" : isPending ? "All caught up" : "Nothing approved yet"}
          </p>
          <p className="mt-1 max-w-sm text-sm text-muted-foreground">
            {totalCount > 0 ? "Try a different search." : isPending ? "New foreheads land here after they're generated." : "Approve foreheads from Pending and they'll show up here."}
          </p>
          {totalCount === 0 && (
            <button type="button" onClick={onGoAdd} className="arcade-btn coral mt-6">
              Make foreheads
            </button>
          )}
        </div>
      ) : (
        <>
          <CelebGrid celebs={celebs} onOpen={setSelected} />
          {!searching && pages.hasNextPage && (
            <div className="mt-8 text-center">
              <button
                type="button"
                onClick={() => void pages.fetchNextPage()}
                disabled={pages.isFetchingNextPage}
                className="arcade-btn"
              >
                {pages.isFetchingNextPage ? "Loading…" : `Load more · ${totalCount - loadedCount} left`}
              </button>
            </div>
          )}
        </>
      )}

      <CelebEditor
        celeb={selected}
        onClose={() => setSelected(null)}
        onChanged={(c) => setSelected(c)}
      />
    </div>
  );
}
