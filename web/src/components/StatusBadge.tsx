const STATUS_LABELS: Record<string, string> = {
  draft: "Draft",
  scheduled: "Scheduled",
  en_route: "En route",
  in_progress: "In progress",
  waiting_for_parts: "Waiting for parts",
  completed: "Completed",
  cancelled: "Cancelled",
};

type Props = {
  status: string;
  className?: string;
};

export function StatusBadge({ status, className }: Props) {
  const key = status.toLowerCase().replace(/\s+/g, "_");
  const label = STATUS_LABELS[key] ?? status.replaceAll("_", " ");
  return (
    <span className={`status-badge status-${key}${className ? ` ${className}` : ""}`}>
      {label}
    </span>
  );
}

export function formatStatusLabel(status: string): string {
  const key = status.toLowerCase().replace(/\s+/g, "_");
  return STATUS_LABELS[key] ?? status.replaceAll("_", " ");
}
