import { useCallback, useState } from 'react';
import { RefreshControl, ScrollView, StyleSheet, Text, View } from 'react-native';
import { router } from 'expo-router';
import { api } from '../../lib/api';
import { useApp, useAutoReload } from '../../lib/AppContext';
import { COLORS, budgetColor, date, money } from '../../lib/format';
import { Button, Card, Empty, ErrorBox, Loading, ProgressBar } from '../../components/ui';
import NeedsUser from '../../components/NeedsUser';

function Dashboard() {
  const { userId } = useApp();
  const [data, setData] = useState(null);
  const [error, setError] = useState(null);
  const [refreshing, setRefreshing] = useState(false);

  const load = useCallback(async () => {
    try {
      setData(await api.dashboard(userId));
      setError(null);
    } catch (e) {
      setError(e.message);
    }
  }, [userId]);

  useAutoReload(load);

  const onRefresh = async () => {
    setRefreshing(true);
    await load();
    setRefreshing(false);
  };

  if (error && !data) return <ErrorBox message={error} onRetry={load} />;
  if (!data) return <Loading />;
  const cur = data.currency;

  return (
    <ScrollView contentContainerStyle={{ padding: 16 }}
                refreshControl={<RefreshControl refreshing={refreshing} onRefresh={onRefresh} />}>
      <Text style={styles.hello}>Salut, {data.fullName}!</Text>

      <View style={styles.balanceCard}>
        <Text style={styles.balanceLabel}>Sold total</Text>
        <Text style={styles.balance}>{money(data.totalBalance, cur)}</Text>
        <View style={{ flexDirection: 'row', marginTop: 12 }}>
          <View style={{ flex: 1 }}>
            <Text style={styles.balanceLabel}>Venituri luna asta</Text>
            <Text style={styles.small}>+{money(data.monthIncome, cur)}</Text>
          </View>
          <View style={{ flex: 1 }}>
            <Text style={styles.balanceLabel}>Cheltuieli luna asta</Text>
            <Text style={styles.small}>-{money(data.monthExpense, cur)}</Text>
          </View>
        </View>
      </View>

      <Button title="Adauga o tranzactie" icon="plus" onPress={() => router.navigate('/adauga')} style={{ marginBottom: 14 }} />

      <Card title="Conturi" icon="bank">
        {data.accounts.map((a) => (
          <View key={a.id} style={styles.row}>
            <Text style={styles.rowText}>{a.name}</Text>
            <Text style={[styles.amount, a.balance < 0 && { color: COLORS.error }]}>{money(a.balance, a.currency)}</Text>
          </View>
        ))}
      </Card>

      <Card title="Bugete luna aceasta" icon="chart-donut">
        {data.budgets.length === 0 ? <Empty text="Nu ai bugete pentru luna asta." /> : null}
        {data.budgets.map((b) => (
          <View key={b.budgetId} style={{ marginBottom: 10 }}>
            <View style={styles.row}>
              <Text style={styles.rowText}>{b.categoryName}</Text>
              <Text style={styles.muted}>{money(b.spent, cur)} / {money(b.limitAmount, cur)}</Text>
            </View>
            <ProgressBar percent={b.percentUsed} color={budgetColor(b.state)} />
          </View>
        ))}
      </Card>

      <Card title="Plati urmatoare" icon="calendar-clock">
        {data.upcomingPayments.length === 0 ? <Empty text="Nicio plata in curand." /> : null}
        {data.upcomingPayments.map((p) => (
          <View key={p.id} style={styles.row}>
            <View style={{ flex: 1 }}>
              <Text style={styles.rowText}>{p.name}</Text>
              <Text style={styles.muted}>{date(p.nextDueDate)}</Text>
            </View>
            <Text style={[styles.amount, { color: COLORS.error }]}>-{money(p.amount, cur)}</Text>
          </View>
        ))}
      </Card>

      <Card title="Tranzactii recente" icon="history">
        {data.recentTransactions.slice(0, 6).map((t) => (
          <View key={t.id} style={styles.row}>
            <View style={{ flex: 1 }}>
              <Text style={styles.rowText} numberOfLines={1}>{t.description || '—'}</Text>
              <Text style={styles.muted}>{date(t.date)} · {t.categoryName || 'fara categorie'}</Text>
            </View>
            <Text style={[styles.amount, { color: t.type === 'INCOME' ? COLORS.success : COLORS.error }]}>
              {t.type === 'INCOME' ? '+' : '-'}{money(t.amount, cur)}
            </Text>
          </View>
        ))}
      </Card>
    </ScrollView>
  );
}

export default function DashboardScreen() {
  return <NeedsUser><Dashboard /></NeedsUser>;
}

const styles = StyleSheet.create({
  hello: { fontSize: 20, fontWeight: '700', color: COLORS.text, marginBottom: 12 },
  balanceCard: { backgroundColor: COLORS.primary, borderRadius: 16, padding: 18, marginBottom: 14 },
  balanceLabel: { color: '#CFE8DF', fontSize: 12 },
  balance: { color: '#fff', fontSize: 30, fontWeight: '700', marginTop: 2 },
  small: { color: '#fff', fontSize: 15, fontWeight: '600', marginTop: 2 },
  row: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', paddingVertical: 6 },
  rowText: { color: COLORS.text, fontSize: 15 },
  muted: { color: COLORS.muted, fontSize: 12 },
  amount: { fontWeight: '600', color: COLORS.text, marginLeft: 8 },
});
