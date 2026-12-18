import { useApp } from '../lib/AppContext';
import { Loading } from './ui';

/** Ecranele cu date apar doar cand utilizatorul e autentificat (altfel _layout arata ecranul de login). */
export default function NeedsUser({ children }) {
  const { userId } = useApp();
  return userId ? children : <Loading />;
}
