import { useEffect, useState } from 'react';

// Use a deadline rather than counting ticks so a background tab catches up.
export function useCountdown(deadline, onExpire) {
  const [, tick] = useState(0);
  const seconds = deadline ? Math.max(0, Math.ceil((deadline - Date.now()) / 1000)) : 0;
  useEffect(() => {
    if (!deadline) return;
    if (!seconds) {
      onExpire?.();
      return;
    }
    const delay = deadline - Date.now() - (seconds - 1) * 1000;
    const timer = setTimeout(() => tick(n => n + 1), Math.max(1, delay + 5));
    return () => clearTimeout(timer);
  }, [deadline, seconds, onExpire]);
  return seconds;
}

export default function HoldClock({ label, seconds }) {
  const minutes = String(Math.floor(seconds / 60)).padStart(2, '0');
  const remainder = String(seconds % 60).padStart(2, '0');
  return (
    <div className={`hold-clock${seconds <= 60 ? ' urgent' : ''}`}>
      <svg aria-hidden="true" width="18" height="18" viewBox="0 0 24 24" fill="none"
           stroke="currentColor" strokeWidth="2" strokeLinecap="round">
        <circle cx="12" cy="12" r="9" />
        <path d="M12 7v5l3 2" />
      </svg>
      <span>{label}</span>
      <strong role="timer" aria-label={label}>{minutes}:{remainder}</strong>
    </div>
  );
}
