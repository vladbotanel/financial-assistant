import { View } from 'react-native';
import { Stack } from 'expo-router';
import { StatusBar } from 'expo-status-bar';
import { AppProvider } from '../lib/AppContext';
import LiveBanner from '../components/LiveBanner';
import { COLORS } from '../lib/format';

export default function RootLayout() {
  return (
    <AppProvider>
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
    </AppProvider>
  );
}
