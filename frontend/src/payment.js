import api from './api';

/**
 * Pays for a PENDING booking, then confirms it with the backend.
 *  MOCK mode     -> no popup, confirms immediately with a fake payment id
 *  RAZORPAY mode -> opens Razorpay checkout (test mode)
 */
export async function payForBooking(booking) {
  const mode = booking.paymentMode
    || (booking.paymentOrderId?.startsWith('order_mock') ? 'MOCK' : 'RAZORPAY');

  const confirm = async (paymentId, signature) => {
    const res = await api.post(`/api/v1/bookings/${booking.bookingId}/confirm`, { paymentId, signature });
    return res.data;
  };

  if (mode === 'MOCK') {
    return confirm('pay_mock_' + Date.now(), 'mock');
  }

  return new Promise((resolve, reject) => {
    const rzp = new window.Razorpay({
      key: booking.razorpayKeyId || import.meta.env.VITE_RAZORPAY_KEY_ID,
      amount: Math.round(Number(booking.amount) * 100),
      currency: 'INR',
      name: 'BookMyShow',
      description: `${booking.movieTitle} - ${booking.seats}`,
      order_id: booking.paymentOrderId,
      handler: async (r) => {
        try { resolve(await confirm(r.razorpay_payment_id, r.razorpay_signature)); }
        catch (e) { reject(e); }
      },
      modal: { ondismiss: () => reject(new Error('Payment cancelled')) },
    });
    rzp.open();
  });
}
