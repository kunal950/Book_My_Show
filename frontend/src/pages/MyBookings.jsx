import { useCallback, useEffect, useRef, useState } from 'react';
import { useLocation } from 'react-router-dom';
import api, { errorMsg } from '../api';
import { useCheckout } from '../useCheckout';
import { formatTime } from './Shows';
import HoldClock, { useCountdown } from '../HoldClock';

function PendingPayment({ booking, pay, cancel, refresh }) {
  const seconds = useCountdown(booking.paymentDeadline, refresh);
  if (!seconds) return <span className="error">Payment window expired</span>;

  return (
    <div className="pending-payment">
      <HoldClock label="Pay within" seconds={seconds} />
      <div className="actions">
        <span className="pill pending">PENDING</span>
        <button className="btn small" onClick={() => pay(booking)}>Pay now</button>
        <button className="link" onClick={() => cancel(booking)}>Cancel</button>
      </div>
    </div>
  );
}

export default function MyBookings() {
  const { checkout, paymentDialog } = useCheckout();
  const location = useLocation();
  const [bookings, setBookings] = useState([]);
  const [message, setMessage] = useState(location.state?.message || '');
  const [error, setError] = useState('');

  const revision = useRef(0);
  const load = useCallback(async () => {
    const request = ++revision.current;
    const started = Date.now();
    try {
      const { data } = await api.get('/api/v1/bookings/mybookings');
      if (request !== revision.current) return;
      const snapshot = Math.round((started + Date.now()) / 2);
      setBookings(data.map(b => b.status === 'PENDING'
        ? { ...b, paymentDeadline: b.paymentRemainingMs > 0 ? snapshot + b.paymentRemainingMs : 0 }
        : b));
    } catch (e) {
      if (request === revision.current) setError(errorMsg(e));
    }
  }, []);

  useEffect(() => {
    load();
    window.addEventListener('focus', load);
    return () => window.removeEventListener('focus', load);
  }, [load]);

  const hasPending = bookings.some(b => b.status === 'PENDING');
  useEffect(() => {
    if (!hasPending) return;
    const timer = setInterval(load, 15000);
    return () => clearInterval(timer);
  }, [hasPending, load]);

  const pay = async (b) => {
    if (b.paymentDeadline <= Date.now()) return load();
    setError('');
    try {
      const res = await checkout(b);
      setMessage(`Booking #${res.bookingId}: ${res.status}`);
    } catch (e) { setError(errorMsg(e)); }
    load();
  };

  const cancel = async (b) => {
    await api.post(`/api/v1/bookings/${b.bookingId}/cancel`).catch((e) => setError(errorMsg(e)));
    load();
  };

  return (
    <>
      {paymentDialog}
      <h2>My Bookings</h2>
      {message && !message.endsWith(': PENDING') && <p className="success">{message}</p>}
      {error && <p className="error">{error}</p>}
      {bookings.length === 0 && <p className="muted">No bookings yet.</p>}
      <div className="list">
        {bookings.map((b) => (
          <div key={b.bookingId} className="card row booking-row">
            <div>
              <strong>#{b.bookingId} · {b.movieTitle}</strong>
              <div className="muted">{b.theatreName} · {formatTime(b.showTime)}</div>
              <div>Seats {b.seats} · ₹{b.amount}</div>
              {b.failureReason && <div className="muted">{b.failureReason}</div>}
            </div>
            {b.status === 'PENDING'
              ? <PendingPayment booking={b} pay={pay} cancel={cancel} refresh={load} />
              : <span className={`pill ${b.status.toLowerCase()}`}>{b.status}</span>}
          </div>
        ))}
      </div>
    </>
  );
}
