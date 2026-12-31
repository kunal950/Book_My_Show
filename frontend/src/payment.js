import api from './api';

async function loadCheckout() {
  if (window.Razorpay) return;
  await new Promise((resolve, reject) => {
    const script = document.createElement('script');
    script.src = 'https://checkout.razorpay.com/v1/checkout.js';
    script.onload = resolve;
    script.onerror = () => reject(new Error('Could not load Razorpay checkout.'));
    document.head.appendChild(script);
  });
}

export const isMockOrder = (booking) => booking.paymentMode === 'MOCK'
  || booking.paymentOrderId?.startsWith('order_mock_');

export async function payForBooking(booking) {
  const confirm = async (paymentId, signature) => {
    const res = await api.post(`/api/v1/bookings/${booking.bookingId}/confirm`, { paymentId, signature });
    return res.data;
  };

  if (isMockOrder(booking)) {
    return confirm('pay_mock_' + Date.now(), 'mock');
  }

  await loadCheckout();
  return new Promise((resolve, reject) => {
    const rzp = new window.Razorpay({
      key: booking.paymentGatewayKeyId || booking.razorpayKeyId || import.meta.env.VITE_RAZORPAY_KEY_ID,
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
