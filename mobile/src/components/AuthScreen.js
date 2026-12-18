import { useState } from 'react';
import { KeyboardAvoidingView, Platform, Pressable, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';
import { MaterialCommunityIcons } from '@expo/vector-icons';
import { useApp, defaultServerUrl } from '../lib/AppContext';
import { COLORS } from '../lib/format';
import { Button, Card, Chip } from './ui';

const CURRENCIES = ['RON', 'EUR', 'USD'];

/** Ecranul afisat cat timp nu esti autentificat: login sau cont nou (+ adresa serverului). */
export default function AuthScreen() {
  const { login, register, serverUrl, saveServerUrl, error } = useApp();
  const [mode, setMode] = useState('login');
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [password2, setPassword2] = useState('');
  const [currency, setCurrency] = useState('RON');
  const [loading, setLoading] = useState(false);
  const [message, setMessage] = useState(null);
  const [showServer, setShowServer] = useState(false);
  const [url, setUrl] = useState(serverUrl);

  const isRegister = mode === 'register';

  const validate = () => {
    if (isRegister && !fullName.trim()) return 'Completeaza numele';
    if (!/.+@.+\..+/.test(email.trim())) return 'Email invalid';
    if (isRegister && password.length < 6) return 'Parola trebuie sa aiba minim 6 caractere';
    if (!password) return 'Completeaza parola';
    if (isRegister && password !== password2) return 'Parolele nu coincid';
    return null;
  };

  const submit = async () => {
    const problem = validate();
    if (problem) {
      setMessage(problem);
      return;
    }
    setLoading(true);
    setMessage(null);
    try {
      if (isRegister) {
        await register({ fullName: fullName.trim(), email: email.trim(), password, currency });
      } else {
        await login(email, password);
      }
    } catch (e) {
      setMessage(e.message);
    } finally {
      setLoading(false);
    }
  };

  const switchMode = () => {
    setMode(isRegister ? 'login' : 'register');
    setMessage(null);
  };

  return (
    <KeyboardAvoidingView style={{ flex: 1, backgroundColor: COLORS.background }}
                          behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
      <ScrollView contentContainerStyle={styles.container} keyboardShouldPersistTaps="handled">
        <View style={styles.header}>
          <View style={styles.logo}><MaterialCommunityIcons name="finance" size={34} color="#fff" /></View>
          <Text style={styles.title}>Asistent financiar</Text>
          <Text style={styles.muted}>{isRegister ? 'Creeaza-ti un cont nou' : 'Intra in contul tau'}</Text>
        </View>

        <Card>
          {message || error ? <Text style={styles.error}>{message || error}</Text> : null}
          {isRegister ? (
            <TextInput value={fullName} onChangeText={setFullName} placeholder="Nume complet" style={styles.input}
                       placeholderTextColor="#9AA5A0" autoComplete="name" />
          ) : null}
          <TextInput value={email} onChangeText={setEmail} placeholder="Email" style={styles.input}
                     placeholderTextColor="#9AA5A0" autoCapitalize="none" autoCorrect={false} keyboardType="email-address"
                     autoComplete="email" />
          <TextInput value={password} onChangeText={setPassword} placeholder="Parola" style={styles.input}
                     placeholderTextColor="#9AA5A0" secureTextEntry autoCapitalize="none"
                     onSubmitEditing={isRegister ? undefined : submit} />
          {isRegister ? (
            <>
              <TextInput value={password2} onChangeText={setPassword2} placeholder="Repeta parola" style={styles.input}
                         placeholderTextColor="#9AA5A0" secureTextEntry autoCapitalize="none" />
              <Text style={[styles.muted, { marginBottom: 6 }]}>Moneda</Text>
              <View style={{ flexDirection: 'row', flexWrap: 'wrap', marginBottom: 6 }}>
                {CURRENCIES.map((c) => <Chip key={c} label={c} selected={currency === c} onPress={() => setCurrency(c)} />)}
              </View>
            </>
          ) : null}
          <Button title={isRegister ? 'Creeaza contul' : 'Intra in cont'} icon={isRegister ? 'account-plus' : 'login'}
                  loading={loading} onPress={submit} style={{ marginTop: 8 }} />
          <Pressable onPress={switchMode} style={{ marginTop: 16, alignItems: 'center' }} hitSlop={8}>
            <Text style={{ color: COLORS.primary, fontWeight: '600' }}>
              {isRegister ? 'Ai deja cont? Intra in cont' : 'Nu ai cont? Creeaza unul nou'}
            </Text>
          </Pressable>
        </Card>

        <Pressable onPress={() => setShowServer((v) => !v)} style={styles.serverToggle} hitSlop={8}>
          <MaterialCommunityIcons name="server" size={16} color={COLORS.muted} />
          <Text style={[styles.muted, { marginLeft: 6 }]}>Server: {serverUrl}</Text>
        </Pressable>
        {showServer ? (
          <Card>
            <Text style={styles.muted}>Pe telefon foloseste IP-ul calculatorului din reteaua Wi-Fi, nu localhost.</Text>
            <TextInput value={url} onChangeText={setUrl} autoCapitalize="none" autoCorrect={false} keyboardType="url"
                       style={styles.input} placeholder="http://192.168.1.10:8083" placeholderTextColor="#9AA5A0" />
            <View style={{ flexDirection: 'row' }}>
              <Button title="Salveaza" icon="content-save" onPress={() => { saveServerUrl(url); setShowServer(false); }}
                      style={{ flex: 1, marginRight: 8 }} />
              <Button title="Implicit" variant="secondary" onPress={() => setUrl(defaultServerUrl())} />
            </View>
          </Card>
        ) : null}
      </ScrollView>
    </KeyboardAvoidingView>
  );
}

const styles = StyleSheet.create({
  container: { padding: 20, paddingTop: 60, flexGrow: 1, justifyContent: 'center' },
  header: { alignItems: 'center', marginBottom: 20 },
  logo: {
    width: 64, height: 64, borderRadius: 32, backgroundColor: COLORS.primary, alignItems: 'center',
    justifyContent: 'center', marginBottom: 12,
  },
  title: { fontSize: 24, fontWeight: '700', color: COLORS.text },
  muted: { color: COLORS.muted, fontSize: 13 },
  error: { color: COLORS.error, marginBottom: 10 },
  input: {
    borderWidth: 1, borderColor: COLORS.border, borderRadius: 10, paddingHorizontal: 12, paddingVertical: 10,
    fontSize: 15, marginBottom: 12, backgroundColor: '#fff',
  },
  serverToggle: { flexDirection: 'row', alignItems: 'center', justifyContent: 'center', marginVertical: 14 },
});
