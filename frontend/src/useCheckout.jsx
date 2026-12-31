import { useEffect, useRef, useState } from 'react';
import { isMockOrder, payForBooking } from './payment';
import HoldClock, { useCountdown } from './HoldClock';

function MockCheckout({ booking, onClose }) {
  const dialog = useRef(null);
  const seconds = useCountdown(booking.paymentDeadline);
  useEffect(() => { dialog.current.showModal(); }, []);

  return (
    <dialog ref={dialog} className="card mock-checkout" aria-labelledby="checkout-title"
            onClose={e => onClose(e.currentTarget.returnValue === 'pay')}>
      <form method="dialog">
        <span className="pill pending">Mock checkout</span>
        <h2 id="checkout-title">{booking.movieTitle}</h2>
        <p>{booking.theatreName} · Seats {booking.seats}</p>
        {seconds > 0 ? <HoldClock label="Pay within" seconds={seconds} />
          : <p className="error">Payment window expired</p>}
        <p className="muted">No money will be charged. You can also finish payment in My Bookings before the hold expires.</p>
        <div className="actions">
          <button className="link" value="later" type="submit">{seconds ? 'Pay later' : 'Close'}</button>
          <button className="btn" disabled={!seconds} value="pay" type="submit">Confirm mock payment · ₹{booking.amount}</button>
        </div>
      </form>
    </dialog>
  );
}

export function useCheckout() {
  const [pending, setPending] = useState(null);

  const checkout = async (booking) => {
    if (isMockOrder(booking)) {
      const paymentDeadline = booking.paymentDeadline ?? Date.now() + booking.paymentRemainingMs;
      const approved = await new Promise(resolve => setPending({ booking: { ...booking, paymentDeadline }, resolve }));
      if (!approved || Date.now() >= paymentDeadline) return booking;
    }
    return payForBooking(booking);
  };

  const paymentDialog = pending && (
    <MockCheckout booking={pending.booking} onClose={approved => {
      setPending(null);
      pending.resolve(approved);
    }} />
  );
  return { checkout, paymentDialog };
}
