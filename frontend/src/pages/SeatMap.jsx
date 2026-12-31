import { useCallback, useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import api, { errorMsg, getUser } from '../api';
import { payForBooking } from '../payment';
import { formatTime } from './Shows';

export default function SeatMap() {
  const { showId } = useParams();
  const navigate = useNavigate();
  const [show, setShow] = useState(null);
  const [seats, setSeats] = useState([]);
  const [selected, setSelected] = useState([]);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const loadSeats = useCallback(() => {
    api.get(`/api/v1/seats/show/${showId}`).then((r) => setSeats(r.data)).catch((e) => setError(errorMsg(e)));
  }, [showId]);

  useEffect(() => {
    api.get(`/api/v1/movies/show/${showId}`).then((r) => setShow(r.data)).catch((e) => setError(errorMsg(e)));
    loadSeats();
    // Simple polling every 5s so you SEE other users' holds appear/expire.
    // (Upgrade idea: push updates over WebSocket like the Stock Trading project.)
    const timer = setInterval(loadSeats, 5000);
    return () => clearInterval(timer);
  }, [showId, loadSeats]);

  // Group "A1..A10", "B1..B10" into rows
  const rows = seats.reduce((acc, s) => {
    const row = s.seatNumber.charAt(0);
    (acc[row] = acc[row] || []).push(s);
    return acc;
  }, {});

  const toggle = (seat) => {
    if (seat.status !== 'AVAILABLE') return;
    setSelected((cur) => cur.includes(seat.seatNumber)
      ? cur.filter((n) => n !== seat.seatNumber)
      : cur.length >= 10 ? cur : [...cur, seat.seatNumber]);
  };

  const book = async () => {
    if (!getUser()) return navigate('/login');
    setBusy(true);
    setError('');
    try {
      const { data: booking } = await api.post('/api/v1/bookings', { showId: Number(showId), seatNumbers: selected });
      const result = await payForBooking(booking);
      navigate('/bookings', { state: { message: `Booking #${result.bookingId}: ${result.status}` } });
    } catch (e) {
      setError(errorMsg(e));
      setSelected([]);
      loadSeats();
    } finally {
      setBusy(false);
    }
  };

  const total = show ? selected.length * Number(show.price) : 0;

  return (
    <>
      {show && (
        <div className="show-head">
          <h2>{show.movieTitle}</h2>
          <p className="muted">{show.theatreName}, {show.city} · {formatTime(show.showTime)} · ₹{show.price} / seat</p>
        </div>
      )}
      <div className="screen">SCREEN THIS WAY</div>
      <div className="seatmap">
        {Object.entries(rows).map(([row, list]) => (
          <div key={row} className="seat-row">
            <span className="row-label">{row}</span>
            {list.map((s) => (
              <button
                key={s.seatNumber}
                className={`seat ${s.status.toLowerCase()} ${selected.includes(s.seatNumber) ? 'selected' : ''}`}
                onClick={() => toggle(s)}
                title={`${s.seatNumber} - ${s.status}`}
              >
                {s.seatNumber.slice(1)}
              </button>
            ))}
          </div>
        ))}
      </div>
      <div className="legend">
        <span><i className="seat available" /> Available</span>
        <span><i className="seat selected" /> Selected</span>
        <span><i className="seat held" /> Held (5 min)</span>
        <span><i className="seat booked" /> Booked</span>
      </div>
      {error && <p className="error center">{error}</p>}
      {selected.length > 0 && (
        <div className="checkout">
          <span>{selected.join(', ')} · <strong>₹{total}</strong></span>
          <button className="btn" disabled={busy} onClick={book}>{busy ? 'Processing...' : 'Book & Pay'}</button>
        </div>
      )}
    </>
  );
}
