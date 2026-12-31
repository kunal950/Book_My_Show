import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import api, { errorMsg } from '../api';

export const formatTime = (iso) =>
  new Date(iso).toLocaleString('en-IN', { weekday: 'short', day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' });

export default function Shows() {
  const { movieId } = useParams();
  const [movie, setMovie] = useState(null);
  const [shows, setShows] = useState([]);
  const [error, setError] = useState('');

  useEffect(() => {
    api.get(`/api/v1/movies/${movieId}`)
        .then((r) => setMovie(r.data)).catch((e) => setError(errorMsg(e)));
    api.get(`/api/v1/movies/${movieId}/shows`)
        .then((r) => setShows(r.data)).catch((e) => setError(errorMsg(e)));
  }, [movieId]);

  return (
    <>
      <h2>{movie?.title}</h2>
      {error && <p className="error">{error}</p>}
      {shows.length === 0 && !error && <p className="muted">No shows yet.</p>}
      <div className="list">
        {shows.map((s) => (
          <Link key={s.showId} to={`/shows/${s.showId}`} className="card row">
            <div>
              <strong>{s.theatreName}</strong>, {s.city}
              <div className="muted">{formatTime(s.showTime)}</div>
            </div>
            <span className="pill">₹{s.price}</span>
          </Link>
        ))}
      </div>
    </>
  );
}
