import React from 'react';
import { Info, Inbox } from 'lucide-react';

/**
 * Small presentational building blocks for AdminDashboard.
 * No data logic lives here: everything is driven by props.
 */

type IconType = React.ComponentType<{ className?: string }>;

/** Keyboard focus ring shared by every interactive element in the admin panel. */
export const FOCUS_RING =
  'focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#2D6A4F] dark:focus-visible:ring-[#52B788] focus-visible:ring-offset-2 focus-visible:ring-offset-white dark:focus-visible:ring-offset-[#202124]';

/** Consistent card surface: radius, border, subtle shadow. */
export const CARD_SURFACE =
  'rounded-2xl bg-white dark:bg-[#202124] border border-slate-200 dark:border-[#3c4043] shadow-sm';

/** Form control style (inputs / selects). */
export const FIELD =
  'w-full px-3 py-2 text-sm rounded-xl bg-slate-100 dark:bg-[#303134] border border-slate-200 dark:border-[#4a4d51] text-slate-900 dark:text-slate-100 placeholder:text-slate-500 dark:placeholder:text-slate-400 focus-visible:outline-none focus-visible:border-[#2D6A4F] focus-visible:ring-2 focus-visible:ring-[#52B788]/60';

/** Table class names (sticky header, zebra rows, hover). */
export const TABLE = {
  wrap: 'overflow-auto max-h-[70vh] overscroll-contain',
  table: 'w-full min-w-[760px] text-left border-separate border-spacing-0 text-sm',
  th: 'sticky top-0 z-10 bg-slate-50 dark:bg-[#28292c] text-slate-600 dark:text-slate-300 text-[11px] uppercase tracking-wide font-semibold py-3 px-4 whitespace-nowrap border-b border-slate-200 dark:border-[#3c4043]',
  tr: 'even:bg-slate-50/70 dark:even:bg-white/[0.03] hover:bg-emerald-50/70 dark:hover:bg-emerald-400/[0.07] transition-colors',
  td: 'py-3 px-4 align-middle border-b border-slate-100 dark:border-[#2c2d30] text-slate-700 dark:text-slate-200',
  muted: 'text-xs text-slate-500 dark:text-slate-400',
};

/* ------------------------------------------------------------------ */
/* Card + header                                                       */
/* ------------------------------------------------------------------ */

export const Card: React.FC<{ children: React.ReactNode; className?: string }> = ({ children, className = '' }) => (
  <section className={`${CARD_SURFACE} ${className}`}>{children}</section>
);

export const CardHeader: React.FC<{
  title: React.ReactNode;
  subtitle?: React.ReactNode;
  right?: React.ReactNode;
  tip?: string;
  icon?: IconType;
  bordered?: boolean;
}> = ({ title, subtitle, right, tip, icon: Icon, bordered }) => (
  <div
    className={`flex flex-wrap items-start justify-between gap-3 ${
      bordered ? 'p-4 sm:p-5 border-b border-slate-200 dark:border-[#3c4043]' : 'mb-4'
    }`}
  >
    <div className="flex items-start gap-3 min-w-0">
      {Icon && (
        <div className="w-9 h-9 rounded-xl bg-emerald-100 dark:bg-emerald-900/40 text-emerald-800 dark:text-emerald-300 flex items-center justify-center shrink-0">
          <Icon className="w-[18px] h-[18px]" />
        </div>
      )}
      <div className="min-w-0">
        <h3 className="text-sm sm:text-base font-semibold text-slate-900 dark:text-white flex items-center gap-1.5">
          <span>{title}</span>
          {tip && <InfoTip text={tip} />}
        </h3>
        {subtitle && <p className="mt-0.5 text-xs text-slate-500 dark:text-slate-400 leading-relaxed">{subtitle}</p>}
      </div>
    </div>
    {right}
  </div>
);

/* ------------------------------------------------------------------ */
/* Tooltip, badge, legend                                              */
/* ------------------------------------------------------------------ */

export const InfoTip: React.FC<{ text: string; align?: 'start' | 'end' }> = ({ text, align = 'start' }) => (
  <span className="relative inline-flex group/tip align-middle">
    <button
      type="button"
      aria-label={text}
      className={`inline-flex items-center justify-center w-5 h-5 rounded-full text-slate-500 dark:text-slate-400 hover:text-[#2D6A4F] dark:hover:text-[#74C69D] cursor-help ${FOCUS_RING}`}
    >
      <Info className="w-3.5 h-3.5" aria-hidden="true" />
    </button>
    <span
      role="tooltip"
      className={`pointer-events-none absolute top-full mt-1.5 z-40 w-60 rounded-lg bg-slate-900 dark:bg-slate-100 text-slate-50 dark:text-slate-900 text-xs font-normal leading-snug normal-case tracking-normal px-3 py-2 shadow-lg opacity-0 group-hover/tip:opacity-100 group-focus-within/tip:opacity-100 motion-safe:transition-opacity ${
        align === 'end' ? 'right-0' : 'left-0'
      }`}
    >
      {text}
    </span>
  </span>
);

const BADGE_TONES = {
  emerald: 'bg-emerald-50 dark:bg-emerald-900/30 text-emerald-800 dark:text-emerald-300 border-emerald-200 dark:border-emerald-800/70',
  amber: 'bg-amber-50 dark:bg-amber-900/30 text-amber-800 dark:text-amber-300 border-amber-200 dark:border-amber-800/70',
  blue: 'bg-blue-50 dark:bg-blue-900/30 text-blue-800 dark:text-blue-300 border-blue-200 dark:border-blue-800/70',
  slate: 'bg-slate-100 dark:bg-[#303134] text-slate-700 dark:text-slate-300 border-slate-200 dark:border-[#4a4d51]',
  red: 'bg-red-50 dark:bg-red-900/30 text-red-800 dark:text-red-300 border-red-200 dark:border-red-800/70',
};
export type BadgeTone = keyof typeof BADGE_TONES;

export const Badge: React.FC<{
  tone?: BadgeTone;
  icon?: IconType;
  children: React.ReactNode;
  title?: string;
  className?: string;
}> = ({ tone = 'slate', icon: Icon, children, title, className = '' }) => (
  <span
    title={title}
    className={`inline-flex items-center gap-1 px-2 py-0.5 rounded-full border text-[11px] font-medium leading-4 whitespace-nowrap ${BADGE_TONES[tone]} ${className}`}
  >
    {Icon && <Icon className="w-3 h-3 shrink-0" aria-hidden="true" />}
    {children}
  </span>
);

export const Legend: React.FC<{ items: { label: string; swatch: string }[] }> = ({ items }) => (
  <ul className="flex flex-wrap items-center gap-x-4 gap-y-1 text-xs text-slate-600 dark:text-slate-300" aria-label="Diagramma belgilari">
    {items.map((it) => (
      <li key={it.label} className="flex items-center gap-1.5">
        <span className={`w-2.5 h-2.5 rounded-[3px] ${it.swatch}`} aria-hidden="true" />
        {it.label}
      </li>
    ))}
  </ul>
);

/* ------------------------------------------------------------------ */
/* Stat cards                                                          */
/* ------------------------------------------------------------------ */

export const TONES = {
  emerald: 'bg-emerald-100 text-emerald-800 dark:bg-emerald-900/40 dark:text-emerald-300',
  blue: 'bg-blue-100 text-blue-800 dark:bg-blue-900/40 dark:text-blue-300',
  violet: 'bg-violet-100 text-violet-800 dark:bg-violet-900/40 dark:text-violet-300',
  teal: 'bg-teal-100 text-teal-800 dark:bg-teal-900/40 dark:text-teal-300',
  amber: 'bg-amber-100 text-amber-800 dark:bg-amber-900/40 dark:text-amber-300',
  slate: 'bg-slate-100 text-slate-700 dark:bg-[#303134] dark:text-slate-300',
};
export type Tone = keyof typeof TONES;

/** Big primary KPI. */
export const StatCard: React.FC<{
  label: string;
  icon: IconType;
  tone: Tone;
  value: React.ReactNode;
  unit?: string;
  tip?: string;
  valueClass?: string;
  children?: React.ReactNode;
}> = ({ label, icon: Icon, tone, value, unit, tip, valueClass = 'text-3xl', children }) => (
  <div className={`${CARD_SURFACE} p-4 sm:p-5 flex flex-col`}>
    <div className="flex items-center justify-between gap-2">
      <span className="text-xs font-semibold uppercase tracking-wide text-slate-600 dark:text-slate-300 flex items-center gap-1">
        {label}
        {tip && <InfoTip text={tip} />}
      </span>
      <span className={`w-8 h-8 rounded-xl flex items-center justify-center shrink-0 ${TONES[tone]}`}>
        <Icon className="w-4 h-4" />
      </span>
    </div>
    <div className="mt-2 flex items-baseline gap-1.5">
      <span className={`${valueClass} font-bold tracking-tight tabular-nums text-slate-900 dark:text-white`}>{value}</span>
      {unit && <span className="text-sm text-slate-500 dark:text-slate-400">{unit}</span>}
    </div>
    {children && <div className="mt-3 pt-3 border-t border-slate-100 dark:border-[#2c2d30] text-xs text-slate-600 dark:text-slate-300 space-y-1.5">{children}</div>}
  </div>
);

/** Compact secondary metric. */
export const MiniStat: React.FC<{
  label: string;
  icon: IconType;
  tone: Tone;
  value: React.ReactNode;
  sub?: React.ReactNode;
  tip?: string;
}> = ({ label, icon: Icon, tone, value, sub, tip }) => (
  <div className="rounded-xl bg-white dark:bg-[#202124] border border-slate-200 dark:border-[#3c4043] p-3 flex items-center gap-3 min-w-0">
    <span className={`w-9 h-9 rounded-lg flex items-center justify-center shrink-0 ${TONES[tone]}`}>
      <Icon className="w-4 h-4" />
    </span>
    <div className="min-w-0">
      <div className="text-[11px] font-medium text-slate-500 dark:text-slate-400 flex items-center gap-1 truncate">
        {label}
        {tip && <InfoTip text={tip} />}
      </div>
      <div className="text-sm font-bold text-slate-900 dark:text-white tabular-nums truncate">{value}</div>
      {sub && <div className="text-[11px] leading-snug text-slate-500 dark:text-slate-400">{sub}</div>}
    </div>
  </div>
);

/** "x accounts / y guests" mini ratio bar. */
export const SplitBar: React.FC<{
  parts: { value: number; className: string; label: string }[];
  /** Full-width equals this value. Defaults to the sum of the parts. */
  scaleMax?: number;
  height?: string;
}> = ({ parts, scaleMax, height = 'h-2' }) => {
  const sum = parts.reduce((s, p) => s + (p.value || 0), 0);
  const max = Math.max(1, scaleMax ?? sum);
  const width = sum > 0 ? Math.max(4, Math.min(100, (sum / max) * 100)) : 0;
  return (
    <div
      className={`w-full ${height} rounded-full bg-slate-100 dark:bg-[#303134] overflow-hidden`}
      role="img"
      aria-label={parts.map((p) => `${p.label}: ${p.value}`).join(', ')}
    >
      <div className="h-full flex motion-safe:transition-all motion-safe:duration-500" style={{ width: `${width}%` }}>
        {parts.map((p) =>
          p.value > 0 ? (
            <div key={p.label} className={`h-full ${p.className}`} style={{ width: `${(p.value / Math.max(1, sum)) * 100}%` }} />
          ) : null
        )}
      </div>
    </div>
  );
};

/* ------------------------------------------------------------------ */
/* Empty / skeleton states                                             */
/* ------------------------------------------------------------------ */

export const EmptyState: React.FC<{
  title: string;
  text?: string;
  icon?: IconType;
  compact?: boolean;
}> = ({ title, text, icon: Icon = Inbox, compact }) => (
  <div className={`flex flex-col items-center justify-center text-center ${compact ? 'py-8' : 'py-14'} px-4`}>
    <div className="w-11 h-11 rounded-2xl bg-slate-100 dark:bg-[#303134] text-slate-500 dark:text-slate-400 flex items-center justify-center mb-3">
      <Icon className="w-5 h-5" />
    </div>
    <p className="text-sm font-semibold text-slate-800 dark:text-slate-100">{title}</p>
    {text && <p className="mt-1 text-xs text-slate-500 dark:text-slate-400 max-w-sm">{text}</p>}
  </div>
);

export const Skeleton: React.FC<{ className?: string }> = ({ className = '' }) => (
  <div className={`rounded-lg bg-slate-200 dark:bg-white/10 motion-safe:animate-pulse ${className}`} aria-hidden="true" />
);

export const DashboardSkeleton: React.FC = () => (
  <main className="flex-1 max-w-[1440px] w-full mx-auto px-3 sm:px-6 py-5 space-y-6" role="status" aria-busy="true">
    <span className="sr-only">Statistika va hisobotlar yuklanmoqda...</span>
    <div className="flex gap-2 border-b border-slate-200 dark:border-[#3c4043] pb-2">
      {[0, 1, 2, 3, 4].map((i) => (
        <Skeleton key={i} className="h-9 w-28 sm:w-36" />
      ))}
    </div>
    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-5 gap-4">
      {[0, 1, 2, 3, 4].map((i) => (
        <div key={i} className={`${CARD_SURFACE} p-5 space-y-3`}>
          <div className="flex justify-between">
            <Skeleton className="h-3 w-24" />
            <Skeleton className="h-8 w-8 rounded-xl" />
          </div>
          <Skeleton className="h-9 w-24" />
          <Skeleton className="h-2 w-full rounded-full" />
          <Skeleton className="h-3 w-40" />
        </div>
      ))}
    </div>
    <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
      {[0, 1].map((i) => (
        <div key={i} className={`${CARD_SURFACE} p-5 space-y-4`}>
          <Skeleton className="h-4 w-56" />
          <div className="h-56 flex items-end gap-2">
            {Array.from({ length: 14 }).map((_, j) => (
              <Skeleton key={j} className="flex-1 rounded-t-md" />
            ))}
          </div>
        </div>
      ))}
    </div>
  </main>
);

/* ------------------------------------------------------------------ */
/* Segmented control                                                   */
/* ------------------------------------------------------------------ */

export function Segmented<T extends string | number>({
  value,
  onChange,
  options,
  ariaLabel,
}: {
  value: T;
  onChange: (v: T) => void;
  options: { id: T; label: string }[];
  ariaLabel: string;
}) {
  return (
    <div
      role="group"
      aria-label={ariaLabel}
      className="inline-flex items-center bg-slate-100 dark:bg-[#303134] p-0.5 rounded-xl border border-slate-200 dark:border-[#4a4d51]"
    >
      {options.map((o) => {
        const active = o.id === value;
        return (
          <button
            key={String(o.id)}
            type="button"
            aria-pressed={active}
            onClick={() => onChange(o.id)}
            className={`px-3 py-1.5 min-h-8 rounded-lg text-xs font-medium whitespace-nowrap cursor-pointer motion-safe:transition-colors ${FOCUS_RING} ${
              active
                ? 'bg-white dark:bg-[#1B4332] text-[#1B4332] dark:text-white shadow-sm'
                : 'text-slate-600 dark:text-slate-300 hover:text-slate-900 dark:hover:text-white'
            }`}
          >
            {o.label}
          </button>
        );
      })}
    </div>
  );
}

/* ------------------------------------------------------------------ */
/* Bar chart (pure divs)                                               */
/* ------------------------------------------------------------------ */

export interface ChartDatum {
  key: string;
  xLabel: string;
  /** Segments are stacked from the bottom up. */
  segments: { value: number; className: string }[];
  total: number;
  /** Text shown above the bar when there are few bars. */
  topLabel?: string;
  tooltip: React.ReactNode;
  ariaLabel: string;
}

function niceScale(maxValue: number): { top: number; ticks: number[] } {
  const v = Math.max(1, maxValue);
  const raw = v / 4;
  const mag = Math.pow(10, Math.floor(Math.log10(raw)));
  const step = Math.max(
    1,
    Math.ceil([1, 2, 2.5, 5, 10].map((m) => m * mag).find((s) => s >= raw) ?? 10 * mag)
  );
  const top = step * Math.ceil(v / step);
  const ticks: number[] = [];
  for (let t = 0; t <= top; t += step) ticks.push(t);
  return { top, ticks };
}

export const BarChart: React.FC<{
  data: ChartDatum[];
  formatTick?: (v: number) => string;
  emptyTitle: string;
  emptyText?: string;
  heightPx?: number;
}> = ({ data, formatTick = (v) => String(v), emptyTitle, emptyText, heightPx = 224 }) => {
  const maxTotal = Math.max(0, ...data.map((d) => d.total));
  if (data.length === 0 || maxTotal === 0) {
    return <EmptyState compact title={emptyTitle} text={emptyText} />;
  }

  const { top, ticks } = niceScale(maxTotal);
  const n = data.length;
  const labelStep = Math.max(1, Math.ceil(n / 8));
  const showTop = n <= 14;

  return (
    <div className="flex gap-2 pt-6">
      {/* Y axis */}
      <div className="relative w-12 shrink-0" style={{ height: heightPx }} aria-hidden="true">
        {ticks.map((t) => (
          <span
            key={t}
            className="absolute right-0 text-[11px] leading-none tabular-nums text-slate-500 dark:text-slate-400"
            style={{ bottom: `${(t / top) * 100}%`, transform: 'translateY(50%)' }}
          >
            {formatTick(t)}
          </span>
        ))}
      </div>

      <div className="flex-1 min-w-0">
        {/* Plot */}
        <div className="relative" style={{ height: heightPx }}>
          {ticks.map((t) => (
            <div
              key={t}
              aria-hidden="true"
              className={`absolute inset-x-0 border-t ${
                t === 0 ? 'border-slate-300 dark:border-[#5f6368]' : 'border-dashed border-slate-200 dark:border-[#34363a]'
              }`}
              style={{ bottom: `${(t / top) * 100}%` }}
            />
          ))}

          <div className="absolute inset-0 flex items-end gap-1 sm:gap-1.5">
            {data.map((d, idx) => {
              const pct = (d.total / top) * 100;
              const align =
                idx < n / 3 ? 'left-0' : idx >= (2 * n) / 3 ? 'right-0' : 'left-1/2 -translate-x-1/2';
              const tipAtTop = pct > 60;
              return (
                <div
                  key={d.key}
                  tabIndex={0}
                  role="img"
                  aria-label={d.ariaLabel}
                  className={`group relative flex-1 min-w-0 h-full flex flex-col items-center justify-end rounded-md hover:bg-slate-100/80 dark:hover:bg-white/5 hover:z-30 focus-visible:z-30 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#2D6A4F] dark:focus-visible:ring-[#52B788]`}
                >
                  {showTop && d.total > 0 && d.topLabel && (
                    <span className="shrink-0 mb-0.5 text-[11px] leading-none font-semibold tabular-nums text-slate-700 dark:text-slate-200">
                      {d.topLabel}
                    </span>
                  )}
                  <div
                    className="shrink-0 w-full max-w-[34px] rounded-t-md overflow-hidden flex flex-col-reverse motion-safe:transition-opacity group-hover:opacity-85"
                    style={{ height: `${pct}%`, minHeight: d.total > 0 ? 3 : 0 }}
                  >
                    {d.segments.map((s, i) =>
                      s.value > 0 ? (
                        <div
                          key={i}
                          className={s.className}
                          style={{ height: `${(s.value / Math.max(1, d.total)) * 100}%` }}
                        />
                      ) : null
                    )}
                  </div>

                  {/* Tooltip */}
                  <div
                    role="tooltip"
                    className={`pointer-events-none absolute ${align} w-max max-w-[220px] rounded-lg bg-slate-900 dark:bg-slate-100 text-slate-50 dark:text-slate-900 text-xs leading-snug px-3 py-2 shadow-xl opacity-0 group-hover:opacity-100 group-focus-visible:opacity-100 motion-safe:transition-opacity`}
                    style={tipAtTop ? { top: 4 } : { bottom: `calc(${pct}% + 24px)` }}
                  >
                    {d.tooltip}
                  </div>
                </div>
              );
            })}
          </div>
        </div>

        {/* X axis */}
        <div className="mt-1.5 flex gap-1 sm:gap-1.5" aria-hidden="true">
          {data.map((d, idx) => (
            <div key={d.key} className="flex-1 min-w-0 flex justify-center">
              {(n - 1 - idx) % labelStep === 0 ? (
                <span className="whitespace-nowrap text-[11px] tabular-nums text-slate-500 dark:text-slate-400">
                  {d.xLabel}
                </span>
              ) : null}
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};
