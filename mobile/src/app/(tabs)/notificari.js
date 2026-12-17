import { useCallback, useEffect, useState } from 'react';
import { FlatList, Pressable, RefreshControl, StyleSheet, Text, View } from 'react-native';
import { MaterialCommunityIcons } from '@expo/vector-icons';
import { api } from '../../lib/api';
import { useApp, useAutoReload } from '../../lib/AppContext';
import { COLORS, NOTIFICATION_ICONS, dateTime } from '../../lib/format';
import { showMessage } from '../../lib/dialogs';
import { Button, Empty, ErrorBox } from '../../components/ui';
import NeedsUser from '../../components/NeedsUser';

function Notifications() {
  const { userId, refreshUnread, banner, unread } = useApp();
  const [items, setItems] = useState([]);
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      setItems(await api.notifications(userId));
      setError(null);
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }, [userId]);

  useAutoReload(load);
  // o notificare noua venita prin WebSocket -> reincarcam lista
  useEffect(() => {
    if (banner) load();
  }, [banner, load]);

  const markRead = async (n) => {
    if (n.read) return;
    try {
      await api.markRead(n.id);
      setItems((list) => list.map((x) => (x.id === n.id ? { ...x, read: true } : x)));
      refreshUnread();
    } catch (e) {
      showMessage('Eroare', e.message);
    }
  };

  const markAll = async () => {
    try {
      await api.markAllRead(userId);
      setItems((list) => list.map((x) => ({ ...x, read: true })));
      refreshUnread();
    } catch (e) {
      showMessage('Eroare', e.message);
    }
  };

  return (
    <View style={{ flex: 1 }}>
      <View style={{ padding: 16, paddingBottom: 8 }}>
        <Button title={`Marcheaza toate ca citite (${unread})`} icon="check-all" variant="secondary"
                disabled={unread === 0} onPress={markAll} />
      </View>
      {error ? <ErrorBox message={error} onRetry={load} /> : null}
      <FlatList
        data={items}
        keyExtractor={(n) => String(n.id)}
        refreshControl={<RefreshControl refreshing={loading} onRefresh={load} />}
        contentContainerStyle={{ paddingHorizontal: 16, paddingBottom: 20 }}
        ListEmptyComponent={!loading ? <Empty text="Nicio notificare." /> : null}
        renderItem={({ item: n }) => {
          const meta = NOTIFICATION_ICONS[n.type] || NOTIFICATION_ICONS.INFO;
          return (
            <Pressable onPress={() => markRead(n)} style={[styles.item, !n.read && styles.unread]}>
              <MaterialCommunityIcons name={meta.icon} size={26} color={meta.color} style={{ marginRight: 12 }} />
              <View style={{ flex: 1 }}>
                <Text style={[styles.title, !n.read && { fontWeight: '700' }]}>{n.title}</Text>
                {n.message ? <Text style={styles.message}>{n.message}</Text> : null}
                <Text style={styles.time}>{dateTime(n.createdAt)}{!n.read ? ' · apasa pentru citit' : ''}</Text>
              </View>
            </Pressable>
          );
        }}
      />
    </View>
  );
}

export default function NotificationsScreen() {
  return <NeedsUser><Notifications /></NeedsUser>;
}

const styles = StyleSheet.create({
  item: {
    flexDirection: 'row', alignItems: 'flex-start', backgroundColor: '#fff', borderRadius: 12, padding: 14,
    marginBottom: 8, borderWidth: 1, borderColor: COLORS.border,
  },
  unread: { backgroundColor: '#EEF6F3', borderColor: '#BFDCD1' },
  title: { fontSize: 15, color: COLORS.text },
  message: { color: '#4A5551', marginTop: 2 },
  time: { color: COLORS.muted, fontSize: 12, marginTop: 4 },
});
