import { useAuth } from './auth/AuthContext.jsx';

// Marcador temporal: la interfaz visual llega tras la aprobación del paso 2.
export default function App() {
  const { estado, usuario } = useAuth();
  return (
    <main>
      <h1>RESCATTO</h1>
      <p>Sesión: {estado}{usuario ? ` (${usuario.role})` : ''}</p>
    </main>
  );
}
