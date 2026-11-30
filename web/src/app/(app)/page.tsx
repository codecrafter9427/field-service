"use client";

import Link from "next/link";
import { useEffect, useState } from "react";

import {
  apiGet,
  type Page,
  type ScheduleItem,
  type ServiceSummaryReport,
  type WorkOrder,
} from "@/lib/api";
import { getToken } from "@/lib/auth";

export default function DashboardPage() {
  const [todayCount, setTodayCount] = useState(0);
  const [unassigned, setUnassigned] = useState(0);
  const [overlaps, setOverlaps] = useState(0);
  const [completionRate, setCompletionRate] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    async function load() {
      const token = getToken();
      if (!token) return;
      try {
        const [orders, schedule, summary] = await Promise.all([
          apiGet<Page<WorkOrder>>("/work-orders?page_size=100", token),
          apiGet<ScheduleItem[]>("/schedule", token),
          apiGet<ServiceSummaryReport>("/reports/service", token),
        ]);
        const start = new Date();
        start.setHours(0, 0, 0, 0);
        const end = new Date();
        end.setHours(23, 59, 59, 999);
        const today = schedule.filter((s) => {
          if (!s.scheduled_start) return false;
          const t = new Date(s.scheduled_start).getTime();
          return t >= start.getTime() && t <= end.getTime();
        });
        setTodayCount(today.length);
        setUnassigned(orders.items.filter((o) => !o.technician_id).length);
        setOverlaps(schedule.filter((s) => s.overlap_warning).length);
        setCompletionRate(summary.completion_rate);
      } catch (err) {
        setError(err instanceof Error ? err.message : "Failed to load dashboard");
      }
    }
    void load();
  }, []);

  return (
    <>
      <h1 className="page-title">Ops board</h1>
      <p className="page-sub">
        Today&apos;s dispatch pulse — jobs on the board, unassigned work, overlap
        warnings, and completion rate.
      </p>
      {error ? <div className="error">{error}</div> : null}

      <div className="metric-strip" aria-label="Dispatch metrics">
        <div className="metric">
          <span className="metric-label">Jobs today</span>
          <span className="metric-value">{todayCount}</span>
        </div>
        <div className="metric">
          <span className="metric-label">Unassigned</span>
          <span className="metric-value">{unassigned}</span>
        </div>
        <div className={`metric${overlaps > 0 ? " warn" : ""}`}>
          <span className="metric-label">Overlap warnings</span>
          <span className="metric-value">{overlaps}</span>
        </div>
        <div className="metric accent">
          <span className="metric-label">Completion rate</span>
          <span className="metric-value">
            {completionRate === null ? "—" : `${completionRate}%`}
          </span>
        </div>
      </div>

      <div className="panel">
        <h2>Jump to work</h2>
        <div className="quick-actions">
          <Link href="/work-orders" className="btn small">
            Work orders
          </Link>
          <Link href="/schedule" className="btn secondary small">
            Schedule board
          </Link>
          <Link href="/reports" className="btn secondary small">
            Labor / parts
          </Link>
          <Link href="/assets" className="btn secondary small">
            Assets &amp; history
          </Link>
          <Link href="/ai" className="btn secondary small">
            AI Assist
          </Link>
        </div>
      </div>
    </>
  );
}
