import { useCallback, useState } from 'react';
import { Pressable, RefreshControl, ScrollView, StyleSheet, Text, View } from 'react-native';
import { MaterialCommunityIcons } from '@expo/vector-icons';
import { api } from '../../lib/api';
import { useApp, useAutoReload } from '../../lib/AppContext';
import { COLORS, MONTHS, budgetColor, money } from '../../lib/format';
import { Card, Empty, ErrorBox, ProgressBar } from '../../components/ui';
import NeedsUser from '../../components/NeedsUser';

function Budgets() {
  const { userId, currency } = useApp();
  const now = new Date();
  const [period, setPeriod] = useState({ year: now.getFullYear(), month: now.getMonth() + 1 });
  const [items, setItems] = useState([]);
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      setItems(await api.budgetStatus(userId, period.year, period.month));
      setError(null);
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }, [userId, period]);

  useAutoReload(load);

  const shift = (delta) => {
    const d = new Date(period.year, period.month - 1 + delta, 1);
    setPeriod({ year: d.getFullYear(), month: d.getMonth() + 1 });
  };

  const limit = items.reduce((s, b) => s + Number(b.limitAmount), 0);
  const spent = items.reduce((s, b) => s + Number(b.spent), 0);
  const percent = limit ? (spent / limit) * 100 : 0;

  return (
    <ScrollView contentContainerStyle={{ padding: 16 }} refreshControl={<RefreshControl refreshing={loading} onRefresh={load} />}>
      <View style={styles.monthNav}>
        <Pressable onPress={() => shift(-1)} hitSlop={10}><MaterialCommunityIcons name="chevron-left" size={28} color={COLORS.primary} /></Pressable>
        <Text style={styles.month}>{MONTHS[period.month - 1]} {period.year}</Text>
        <Pressable onPress={() => shift(1)} hitSlop={10}><MaterialCommunityIcons name="chevron-right" size={28} color={COLORS.primary} /></Pressable>
      </View>
      {error ? <ErrorBox message={error} onRetry={load} /> : null}

      <Card title="Total" icon="sigma">
        <View style={styles.row}>
          <Text style={styles.text}>{money(spent, currency)} cheltuiti</Text>
          <Text style={styles.muted}>din {money(limit, currency)}</Text>
        </View>
        <ProgressBar percent={percent} height={12}
                     color={percent >= 100 ? COLORS.error : percent >= 80 ? COLORS.warning : COLORS.primary} />
      </Card>

      {items.length === 0 && !loading ? <Empty text="Nu ai bugete pentru aceasta luna." /> : null}
      {items.map((b) => (
        <Card key={b.budgetId}>
          <View style={styles.row}>
            <View style={{ flexDirection: 'row', alignItems: 'center' }}>
              <View style={[styles.dot, { backgroundColor: b.categoryColor }]} />
              <Text style={[styles.text, { fontWeight: '600' }]}>{b.categoryName}</Text>
            </View>
            <Text style={{ color: budgetColor(b.state), fontWeight: '700' }}>{Math.round(b.percentUsed)}%</Text>
          </View>
          <ProgressBar percent={b.percentUsed} color={budgetColor(b.state)} />
          <View style={[styles.row, { marginTop: 6 }]}>
            <Text style={styles.muted}>{money(b.spent, currency)} / {money(b.limitAmount, currency)}</Text>
            <Text style={[styles.muted, b.remaining < 0 && { color: COLORS.error }]}>
              {b.remaining >= 0 ? `mai ai ${money(b.remaining, currency)}` : `depasit cu ${money(-b.remaining, currency)}`}
            </Text>
          </View>
        </Card>
      ))}
    </ScrollView>
  );
}

export default function BudgetsScreen() {
  return <NeedsUser><Budgets /></NeedsUser>;
}

const styles = StyleSheet.create({
  monthNav: { flexDirection: 'row', alignItems: 'center', justifyContent: 'center', marginBottom: 12 },
  month: { fontSize: 18, fontWeight: '600', marginHorizontal: 16, color: COLORS.text, minWidth: 150, textAlign: 'center' },
  row: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center', marginBottom: 6 },
  text: { color: COLORS.text, fontSize: 15 },
  muted: { color: COLORS.muted, fontSize: 12 },
  dot: { width: 10, height: 10, borderRadius: 5, marginRight: 8 },
});
