import { useEffect, useState } from 'react';
import { useLocation } from 'react-router-dom';
import api, { errorMsg } from '../api';
import { payForBooking } from '../payment';
import { formatTime } from './Shows';

export default function MyBookings() {
  const location = useLocation();
  const [bookings, setBookings] = useState([]);
  const [message, setMessage] = useState(location.state?.message || '');
  const [error, setError] = useState('');

  const load = () => api.get('/api/v1/bookings/mybookings')
      .then((r) => setBookings(r.data)).catch((e) => setError(errorMsg(e)));
  useEffect(() => { load(); }, []);

  const pay = async (b) => {
    try {
      const res = await payForBooking(b);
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
      <h2>My Bookings</h2>
      {message && <p className="success">{message}</p>}
      {error && <p className="error">{error}</p>}
      {bookings.length === 0 && <p className="muted">No bookings yet.</p>}
      <div className="list">
        {bookings.map((b) => (
          <div key={b.bookingId} className="card row">
            <div>
              <strong>#{b.bookingId} · {b.movieTitle}</strong>
              <div className="muted">{b.theatreName} · {formatTime(b.showTime)}</div>
              <div>Seats {b.seats} · ₹{b.amount}</div>
              {b.failureReason && <div className="muted">{b.failureReason}</div>}
            </div>
            <div className="actions">
              <span className={`pill ${b.status.toLowerCase()}`}>{b.status}</span>
              {b.status === 'PENDING' && (
                <>
                  <button className="btn small" onClick={() => pay(b)}>Pay now</button>
                  <button className="link" onClick={() => cancel(b)}>Cancel</button>
                </>
              )}
            </div>
          </div>
        ))}
      </div>
    </>
  );
}
