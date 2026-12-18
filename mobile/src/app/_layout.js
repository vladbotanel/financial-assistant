import { View } from 'react-native';
import { Stack } from 'expo-router';
import { StatusBar } from 'expo-status-bar';
import { AppProvider, useApp } from '../lib/AppContext';
import LiveBanner from '../components/LiveBanner';
import AuthScreen from '../components/AuthScreen';
import { Loading } from '../components/ui';
import { COLORS } from '../lib/format';

/** Fara login vezi doar ecranul de autentificare; dupa login, tab-urile aplicatiei. */
function Gate() {
  const { ready, authChecked, userId } = useApp();
  if (!ready || !authChecked) return <View style={{ flex: 1, backgroundColor: COLORS.background }}><Loading /></View>;
  if (!userId) {
    return (
      <>
        <StatusBar style="dark" />
        <AuthScreen />
      </>
    );
  }
  return (
      <View style={{ flex: 1 }}>
        <StatusBar style="light" />
        <Stack screenOptions={{
          headerStyle: { backgroundColor: COLORS.primary },
          headerTintColor: '#fff',
          contentStyle: { backgroundColor: COLORS.background },
        }}>
          <Stack.Screen name="(tabs)" options={{ headerShown: false }} />
          <Stack.Screen name="setari" options={{ title: 'Setari' }} />
        </Stack>
        <LiveBanner />
      </View>
  );
}

export default function RootLayout() {
  return (
    <AppProvider>
      <Gate />
    </AppProvider>
  );
}
