import { Text, View } from 'react-native';
import { router } from 'expo-router';
import { useApp } from '../lib/AppContext';
import { COLORS } from '../lib/format';
import { Button, Loading } from './ui';

/** Afiseaza ecranul doar daca avem conexiune la server si un utilizator ales. */
export default function NeedsUser({ children }) {
  const { ready, usersLoaded, userId, error, serverUrl, loadUsers } = useApp();
  if (userId) return children;
  if (!ready || !usersLoaded) return <Loading />;
  return (
    <View style={{ flex: 1, padding: 24, justifyContent: 'center', backgroundColor: COLORS.background }}>
      <Text style={{ fontSize: 18, fontWeight: '700', marginBottom: 8, color: COLORS.text }}>
        {error ? 'Nu ma pot conecta la server' : 'Nu exista utilizatori'}
      </Text>
      <Text style={{ color: COLORS.muted, marginBottom: 20 }}>
        {error
          ? `Adresa curenta: ${serverUrl}\n\nVerifica sa fie pornit backend-ul si ca telefonul e in aceeasi retea Wi-Fi cu calculatorul.`
          : 'Creeaza un utilizator din aplicatia web.'}
      </Text>
      <Button title="Reincearca" icon="refresh" onPress={loadUsers} style={{ marginBottom: 10 }} />
      <Button title="Setari server" icon="cog" variant="secondary" onPress={() => router.push('/setari')} />
    </View>
  );
}
