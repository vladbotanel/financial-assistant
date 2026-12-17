import { useEffect } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { MaterialCommunityIcons } from '@expo/vector-icons';
import { router } from 'expo-router';
import { useApp } from '../lib/AppContext';
import { NOTIFICATION_ICONS } from '../lib/format';

/** Afiseaza 6 secunde, in partea de sus, notificarea primita live prin WebSocket. */
export default function LiveBanner() {
  const { banner, setBanner } = useApp();
  const insets = useSafeAreaInsets();

  useEffect(() => {
    if (!banner) return undefined;
    const t = setTimeout(() => setBanner(null), 6000);
    return () => clearTimeout(t);
  }, [banner, setBanner]);

  if (!banner) return null;
  const meta = NOTIFICATION_ICONS[banner.type] || NOTIFICATION_ICONS.INFO;
  return (
    <View style={[styles.wrap, { top: insets.top + 8 }]} pointerEvents="box-none">
      <Pressable
        style={[styles.banner, { borderLeftColor: meta.color }]}
        onPress={() => {
          setBanner(null);
          router.navigate('/notificari');
        }}>
        <MaterialCommunityIcons name={meta.icon} size={26} color={meta.color} style={{ marginRight: 10 }} />
        <View style={{ flex: 1 }}>
          <Text style={styles.title}>{banner.title}</Text>
          {banner.message ? <Text style={styles.message} numberOfLines={3}>{banner.message}</Text> : null}
        </View>
      </Pressable>
    </View>
  );
}

const styles = StyleSheet.create({
  wrap: { position: 'absolute', left: 12, right: 12, zIndex: 100 },
  banner: {
    flexDirection: 'row', alignItems: 'center', backgroundColor: '#fff', borderRadius: 12, padding: 14,
    borderLeftWidth: 5, shadowColor: '#000', shadowOpacity: 0.2, shadowRadius: 10, shadowOffset: { width: 0, height: 4 },
    elevation: 8,
  },
  title: { fontWeight: '700', fontSize: 15, color: '#1D2522' },
  message: { color: '#4A5551', marginTop: 2 },
});
