import { Link, Route, Routes, useNavigate } from 'react-router-dom';
import { getUser } from './api';
import Login from './pages/Login';
import Movies from './pages/Movies';
import Shows from './pages/Shows';
import SeatMap from './pages/SeatMap';
import MyBookings from './pages/MyBookings';

export default function App() {
  const navigate = useNavigate();
  const user = getUser();

  const logout = () => {
    sessionStorage.removeItem('token');
    sessionStorage.removeItem('user');
    navigate('/login');
  };

  return (
    <>
      <nav className="nav">
        <Link to="/" className="brand">🎬 BookMyShow</Link>
        <Link to="/">Movies</Link>
        {user && <Link to="/bookings">My Bookings</Link>}
        <span className="spacer" />
        {user
          ? <><span className="muted">Hi, {user.name}</span><button className="link" onClick={logout}>Logout</button></>
          : <Link to="/login">Login</Link>}
      </nav>
      <main className="container">
        <Routes>
          <Route path="/" element={<Movies />} />
          <Route path="/login" element={<Login />} />
          <Route path="/movies/:movieId" element={<Shows />} />
          <Route path="/shows/:showId" element={<SeatMap />} />
          <Route path="/bookings" element={<MyBookings />} />
        </Routes>
      </main>
    </>
  );
}
