import { useCallback, useEffect, useState, useRef } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import api, { errorMsg, getUser } from '../api';
import { useCheckout } from '../useCheckout';
import { formatTime } from './Shows';
import HoldClock, { useCountdown } from '../HoldClock';

export default function SeatMap() {
  const { showId } = useParams();
  const navigate = useNavigate();
  const [show, setShow] = useState(null);
  const [seats, setSeats] = useState([]);
  const held = seats.filter(s => s.selectedByMe);
  const selected = held.map(s => s.seatNumber);
  const earliest = held.reduce((first, seat) =>
    !first || seat.expiresAt < first.expiresAt ? seat : first, null);
  const deadline = earliest?.expiresAt;
  const { checkout, paymentDialog } = useCheckout();
  const revision = useRef(0);
  const [updating, setUpdating] = useState(false);
  const signedIn = Boolean(getUser());
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const loadSeats = useCallback(async () => {
    const id = ++revision.current;
    const path = signedIn ? 'selection' : 'show';
    try {
      const started = Date.now();
      const { data } = await api.get(`/api/v1/seats/${path}/${showId}`);
      // Estimate the server's snapshot time without relying on synchronized clocks.
      const snapshot = Math.round((started + Date.now()) / 2);
      if (id === revision.current) setSeats(data.map(seat => seat.selectedByMe
        ? { ...seat, expiresAt: snapshot + seat.holdRemainingMs }
        : seat));
    } catch (e) {
      if (id === revision.current) setError(errorMsg(e));
    }
  }, [showId, signedIn]);

  const seconds = useCountdown(deadline, loadSeats);

  useEffect(() => {
    api.get(`/api/v1/movies/show/${showId}`).then((r) => setShow(r.data)).catch((e) => setError(errorMsg(e)));
    loadSeats();
    // Redis expiry has no websocket event. Polling also covers a disconnected socket.
    const socket = new WebSocket(`${location.protocol === 'https:' ? 'wss' : 'ws'}://${location.host}/ws/seats/${showId}`);
    socket.onmessage = loadSeats;
    const timer = setInterval(loadSeats, 3000);
    window.addEventListener('focus', loadSeats);
    return () => {
      revision.current++;
      clearInterval(timer);
      window.removeEventListener('focus', loadSeats);
      socket.close();
    };
  }, [showId, loadSeats]);

  // Group "A1..A10", "B1..B10" into rows
  const rows = seats.reduce((acc, s) => {
    const row = s.seatNumber.charAt(0);
    (acc[row] = acc[row] || []).push(s);
    return acc;
  }, {});

  const toggle = async (seat) => {
    if (!signedIn) return navigate('/login');
    if (!seat.selectedByMe && selected.length >= 10) return setError('Select at most 10 seats.');
    setUpdating(true);
    setError('');
    try {
      const url = `/api/v1/seats/selection/${showId}/${seat.seatNumber}`;
      if (seat.selectedByMe) await api.delete(url);
      else await api.put(url);
    } catch (e) {
      setError(errorMsg(e));
    } finally {
      await loadSeats();
      setUpdating(false);
    }
  };

  const book = async () => {
    if (!getUser()) return navigate('/login');
    if (!deadline || deadline <= Date.now()) return loadSeats();
    setBusy(true);
    setError('');
    try {
      const { data: booking } = await api.post('/api/v1/bookings', { showId: Number(showId), seatNumbers: selected });
      loadSeats();
      const result = await checkout(booking);
      navigate('/bookings', { state: { message: `Booking #${result.bookingId}: ${result.status}` } });
    } catch (e) {
      setError(errorMsg(e));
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
                className={`seat ${s.selectedByMe ? 'selected' : s.status.toLowerCase()}`}
                disabled={busy || updating || (!s.selectedByMe && s.status !== 'AVAILABLE')}
                aria-pressed={s.selectedByMe}
                onClick={() => toggle(s)}
                title={`${s.seatNumber} - ${s.selectedByMe ? "Held for you" : s.status}`}
              >
                {s.seatNumber.slice(1)}
              </button>
            ))}
          </div>
        ))}
      </div>
      <div className="legend">
        <span><i className="seat available" /> Available</span>
        <span><i className="seat selected" /> Held for you</span>
        <span><i className="seat held" /> Held</span>
        <span><i className="seat booked" /> Booked</span>
      </div>
      <p className="muted center">{signedIn ? 'Seats are held for 5 minutes. Click a pink seat to release it.' : 'Sign in to hold seats.'}</p>
      {paymentDialog}
      {error && <p className="error center">{error}</p>}
      {selected.length > 0 && (
        <div className="checkout">
          <span className="checkout-seats">{selected.join(', ')} · <strong>₹{total}</strong></span>
          <HoldClock seconds={seconds} label={held.length > 1 ? `${earliest.seatNumber} expires in` : 'Hold expires in'} />
          <button className="btn" disabled={busy || updating || !seconds} onClick={book}>{busy ? 'Processing...' : 'Book & Pay'}</button>
        </div>
      )}
    </>
  );
}
