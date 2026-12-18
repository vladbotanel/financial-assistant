import { useState } from 'react';
import { ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';
import { MaterialCommunityIcons } from '@expo/vector-icons';
import { useApp, defaultServerUrl } from '../lib/AppContext';
import { COLORS } from '../lib/format';
import { Button, Card } from '../components/ui';

export default function SettingsScreen() {
  const { serverUrl, saveServerUrl, currentUser, logout, checkAuth, error, connected } = useApp();
  const [url, setUrl] = useState(serverUrl);
  const [testing, setTesting] = useState(false);

  const apply = async () => {
    setTesting(true);
    await saveServerUrl(url);
    await checkAuth();
    setTesting(false);
  };

  return (
    <ScrollView contentContainerStyle={{ padding: 16 }} keyboardShouldPersistTaps="handled">
      <Card title="Server" icon="server">
        <Text style={styles.muted}>Adresa backend-ului Spring Boot. Pe telefon foloseste IP-ul calculatorului din reteaua Wi-Fi, nu localhost.</Text>
        <TextInput value={url} onChangeText={setUrl} autoCapitalize="none" autoCorrect={false} keyboardType="url"
                   style={styles.input} placeholder="http://192.168.1.10:8083" placeholderTextColor="#9AA5A0" />
        <View style={{ flexDirection: 'row' }}>
          <Button title="Salveaza si testeaza" icon="lan-connect" loading={testing} onPress={apply} style={{ flex: 1, marginRight: 8 }} />
          <Button title="Implicit" variant="secondary" onPress={() => setUrl(defaultServerUrl())} />
        </View>
        <View style={styles.status}>
          <MaterialCommunityIcons name={error ? 'close-circle' : 'check-circle'} size={18} color={error ? COLORS.error : COLORS.success} />
          <Text style={[styles.muted, { marginLeft: 6, flex: 1 }]}>
            {error ? error : `Conectat la ${serverUrl}`}
          </Text>
        </View>
        <View style={styles.status}>
          <MaterialCommunityIcons name={connected ? 'access-point' : 'access-point-off'} size={18}
                                  color={connected ? COLORS.success : COLORS.muted} />
          <Text style={[styles.muted, { marginLeft: 6 }]}>
            WebSocket (notificari live): {connected ? 'conectat' : 'deconectat'}
          </Text>
        </View>
      </Card>

      <Card title="Contul meu" icon="account">
        {currentUser ? (
          <View style={styles.user}>
            <MaterialCommunityIcons name="account-circle" size={36} color={COLORS.primary} />
            <View style={{ marginLeft: 10, flex: 1 }}>
              <Text style={{ fontSize: 15, color: COLORS.text }}>
                {currentUser.fullName}{currentUser.role === 'ADMIN' ? ' (admin)' : ''}
              </Text>
              <Text style={styles.muted}>{currentUser.email} · {currentUser.currency}</Text>
            </View>
          </View>
        ) : null}
        <Button title="Deconectare" icon="logout" variant="secondary" onPress={logout} style={{ marginTop: 8 }} />
      </Card>
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  muted: { color: COLORS.muted, fontSize: 13 },
  input: {
    borderWidth: 1, borderColor: COLORS.border, borderRadius: 10, paddingHorizontal: 12, paddingVertical: 10,
    fontSize: 15, marginVertical: 12, backgroundColor: '#fff',
  },
  status: { flexDirection: 'row', alignItems: 'center', marginTop: 12 },
  user: { flexDirection: 'row', alignItems: 'center', paddingVertical: 10 },
});
