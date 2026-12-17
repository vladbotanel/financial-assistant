import { useCallback, useEffect, useRef, useState } from 'react';
import { FlatList, Pressable, RefreshControl, StyleSheet, Text, TextInput, View } from 'react-native';
import { MaterialCommunityIcons } from '@expo/vector-icons';
import { api } from '../../lib/api';
import { useApp, useAutoReload } from '../../lib/AppContext';
import { COLORS, date, money } from '../../lib/format';
import { confirmAsync, showMessage } from '../../lib/dialogs';
import { Chip, Empty, ErrorBox } from '../../components/ui';
import NeedsUser from '../../components/NeedsUser';

const TYPES = [
  { value: null, label: 'Toate' },
  { value: 'EXPENSE', label: 'Cheltuieli' },
  { value: 'INCOME', label: 'Venituri' },
];

function Transactions() {
  const { userId, currency } = useApp();
  const [items, setItems] = useState([]);
  const [q, setQ] = useState('');
  const [search, setSearch] = useState(''); // textul cautat, aplicat la 400 ms dupa ultima tasta
  const lastRequest = useRef(0);
  const [type, setType] = useState(null);
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    const t = setTimeout(() => setSearch(q.trim()), 400);
    return () => clearTimeout(t);
  }, [q]);

  const load = useCallback(async () => {
    // daca pleaca mai multe cereri una dupa alta, folosim doar raspunsul ultimei
    const requestId = ++lastRequest.current;
    setLoading(true);
    try {
      const result = await api.transactions({ userId, q: search, type });
      if (requestId !== lastRequest.current) return;
      setItems(result);
      setError(null);
    } catch (e) {
      if (requestId === lastRequest.current) setError(e.message);
    } finally {
      if (requestId === lastRequest.current) setLoading(false);
    }
  }, [userId, search, type]);

  useAutoReload(load);

  const remove = async (t) => {
    const ok = await confirmAsync('Stergi tranzactia?', `${t.description || 'Tranzactia'} · ${money(t.amount, currency)}\nSoldul contului va fi corectat.`, 'Sterge');
    if (!ok) return;
    try {
      await api.deleteTransaction(t.id);
      setItems((list) => list.filter((x) => x.id !== t.id));
    } catch (e) {
      showMessage('Eroare', e.message);
    }
  };

  const total = items.reduce((s, t) => s + (t.type === 'INCOME' ? 1 : -1) * Number(t.amount), 0);

  return (
    <View style={{ flex: 1 }}>
      <View style={styles.filters}>
        <View style={styles.search}>
          <MaterialCommunityIcons name="magnify" size={20} color={COLORS.muted} />
          <TextInput value={q} onChangeText={setQ} placeholder="Cauta (ex: Lidl, Bolt)" placeholderTextColor="#9AA5A0" style={styles.input}
                     returnKeyType="search" onSubmitEditing={() => setSearch(q.trim())} />
        </View>
        <View style={{ flexDirection: 'row', marginTop: 10 }}>
          {TYPES.map((t) => (
            <Chip key={String(t.value)} label={t.label} selected={type === t.value} onPress={() => setType(t.value)} />
          ))}
        </View>
        <Text style={styles.muted}>{items.length === 1 ? '1 tranzactie' : `${items.length} tranzactii`} · bilant {money(total, currency)} · tine apasat pentru stergere</Text>
      </View>
      {error ? <ErrorBox message={error} onRetry={load} /> : null}
      <FlatList
        data={items}
        keyExtractor={(t) => String(t.id)}
        refreshControl={<RefreshControl refreshing={loading} onRefresh={load} />}
        contentContainerStyle={{ paddingHorizontal: 16, paddingBottom: 20 }}
        ListEmptyComponent={!loading ? <Empty text="Nicio tranzactie gasita." /> : null}
        renderItem={({ item: t }) => (
          <Pressable onLongPress={() => remove(t)} style={styles.item}>
            <View style={[styles.dot, { backgroundColor: t.categoryColor || '#BDBDBD' }]} />
            <View style={{ flex: 1 }}>
              <Text style={styles.title} numberOfLines={1}>{t.description || '—'}</Text>
              <Text style={styles.muted}>
                {date(t.date)} · {t.categoryName || 'fara categorie'}{t.aiCategorized ? ' (AI)' : ''} · {t.accountName}
              </Text>
            </View>
            <Text style={[styles.amount, { color: t.type === 'INCOME' ? COLORS.success : COLORS.error }]}>
              {t.type === 'INCOME' ? '+' : '-'}{money(t.amount, currency)}
            </Text>
            <Pressable onPress={() => remove(t)} hitSlop={8} style={{ marginLeft: 8 }}>
              <MaterialCommunityIcons name="trash-can-outline" size={20} color={COLORS.muted} />
            </Pressable>
          </Pressable>
        )}
      />
    </View>
  );
}

export default function TransactionsScreen() {
  return <NeedsUser><Transactions /></NeedsUser>;
}

const styles = StyleSheet.create({
  filters: { padding: 16, paddingBottom: 8 },
  search: {
    flexDirection: 'row', alignItems: 'center', backgroundColor: '#fff', borderRadius: 10,
    borderWidth: 1, borderColor: COLORS.border, paddingHorizontal: 10,
  },
  input: { flex: 1, paddingVertical: 10, paddingHorizontal: 8, fontSize: 15 },
  item: {
    flexDirection: 'row', alignItems: 'center', backgroundColor: '#fff', borderRadius: 12,
    padding: 12, marginBottom: 8, borderWidth: 1, borderColor: COLORS.border,
  },
  dot: { width: 10, height: 10, borderRadius: 5, marginRight: 10 },
  title: { fontSize: 15, color: COLORS.text },
  muted: { color: COLORS.muted, fontSize: 12, marginTop: 2 },
  amount: { fontWeight: '700', marginLeft: 8 },
});
