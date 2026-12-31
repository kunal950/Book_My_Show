import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import api, { errorMsg } from '../api';

export default function Login() {
  const navigate = useNavigate();
  const [isRegister, setIsRegister] = useState(false);
  const [form, setForm] = useState({ name: '', email: '', password: '' });
  const [error, setError] = useState('');

  const submit = async (e) => {
    e.preventDefault();
    setError('');
    try {
      const url = isRegister ? '/api/v1/users/register' : '/api/v1/users/login';
      const { data } = await api.post(url, form);
      sessionStorage.setItem('token', data.accessToken);
      sessionStorage.setItem('user', JSON.stringify({ id: data.userId, name: data.name, email: data.email }));
      navigate('/');
    } catch (err) {
      setError(errorMsg(err));
    }
  };

  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });

  return (
    <div className="card narrow">
      <h2>{isRegister ? 'Create account' : 'Login'}</h2>
      <form onSubmit={submit} className="form">
        {isRegister && <input placeholder="Name" value={form.name} onChange={set('name')} />}
        <input placeholder="Email" value={form.email} onChange={set('email')} />
        <input placeholder="Password" type="password" value={form.password} onChange={set('password')} />
        {error && <p className="error">{error}</p>}
        <button className="btn">{isRegister ? 'Register' : 'Login'}</button>
      </form>
      <button className="link" onClick={() => setIsRegister(!isRegister)}>
        {isRegister ? 'Already have an account? Login' : "New here? Create an account"}
      </button>
    </div>
  );
}
