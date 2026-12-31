import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import api, { errorMsg } from '../api';

export default function Movies() {
  const [movies, setMovies] = useState([]);
  const [error, setError] = useState('');

  useEffect(() => {
    api.get('/api/v1/movies').then((r) => setMovies(r.data)).catch((e) => setError(errorMsg(e)));
  }, []);

  return (
    <>
      <h2>Now Showing</h2>
      {error && <p className="error">{error}</p>}
      <div className="grid">
        {movies.map((m) => (
          <Link key={m.id} to={`/movies/${m.id}`} className="card movie">
            <div className="poster">{m.title.charAt(0)}</div>
            <h3>{m.title}</h3>
            <p className="muted">{m.genre} · {m.language} · {m.durationMinutes} min</p>
            <p>{m.description}</p>
          </Link>
        ))}
      </div>
    </>
  );
}
