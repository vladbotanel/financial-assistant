import { useCallback, useState } from 'react';
import { KeyboardAvoidingView, Platform, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';
import { router, useFocusEffect } from 'expo-router';
import { api } from '../../lib/api';
import { useApp } from '../../lib/AppContext';
import { COLORS, money, today } from '../../lib/format';
import { showMessage } from '../../lib/dialogs';
import { Button, Card, Chip } from '../../components/ui';
import NeedsUser from '../../components/NeedsUser';

/** AAAA-LL-ZZ si o zi care exista (respinge 2026-02-31). */
function isValidDate(value) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value)) return false;
  const d = new Date(`${value}T00:00:00Z`);
  return !Number.isNaN(d.getTime()) && d.toISOString().slice(0, 10) === value;
}

const emptyForm = () => ({ type: 'EXPENSE', amount: '', description: '', categoryId: null, accountId: null, date: today() });

function AddTransaction() {
  const { userId, setBanner, currency } = useApp();
  const [accounts, setAccounts] = useState([]);
  const [categories, setCategories] = useState([]);
  const [form, setForm] = useState(emptyForm());
  const [suggestion, setSuggestion] = useState(null);
  const [suggesting, setSuggesting] = useState(false);
  const [saving, setSaving] = useState(false);

  const set = (patch) => setForm((f) => ({ ...f, ...patch }));

  useFocusEffect(useCallback(() => {
    (async () => {
      try {
        const [acc, cat] = await Promise.all([api.accounts(userId), api.categories(userId)]);
        setAccounts(acc);
        setCategories(cat);
        // dupa schimbarea utilizatorului, contul/categoria alese inainte nu mai sunt ale lui -> le resetam
        setForm((f) => ({
          ...f,
          accountId: acc.some((a) => a.id === f.accountId)
            ? f.accountId
            : (acc.find((a) => a.type === 'CHECKING') ?? acc[0])?.id ?? null,
          categoryId: cat.some((c) => c.id === f.categoryId) ? f.categoryId : null,
        }));
        setSuggestion(null);
      } catch (e) {
        showMessage('Eroare', e.message);
      }
    })();
  }, [userId]));

  const visibleCategories = categories.filter((c) => c.type === form.type);

  const suggest = async () => {
    if (!form.description.trim()) {
      showMessage('Scrie intai o descriere', 'De exemplu: "Kaufland cumparaturi" sau "Bilet tren Cluj"');
      return;
    }
    setSuggesting(true);
    try {
      const res = await api.suggestCategory({
        userId, description: form.description, amount: Number(form.amount) || null, type: form.type,
      });
      setSuggestion(res);
      if (res.categoryId) set({ categoryId: res.categoryId });
    } catch (e) {
      showMessage('Eroare AI', e.message);
    } finally {
      setSuggesting(false);
    }
  };

  const save = async () => {
    const amount = Number(String(form.amount).replace(',', '.'));
    if (!(amount > 0)) return showMessage('Suma invalida', 'Introdu o suma mai mare decat 0.');
    if (!form.accountId) return showMessage('Alege un cont');
    if (!isValidDate(form.date)) return showMessage('Data invalida', 'Formatul este AAAA-LL-ZZ, de exemplu 2026-12-15.');
    if (form.description.length > 255) return showMessage('Descriere prea lunga', 'Maxim 255 de caractere.');
    setSaving(true);
    try {
      const saved = await api.createTransaction({
        ...form, amount, autoCategorize: !form.categoryId,
      });
      setForm({ ...emptyForm(), accountId: form.accountId });
      setSuggestion(null);
      setBanner({
        key: Date.now(), type: 'PAYMENT_PROCESSED', title: 'Tranzactie salvata',
        message: `${saved.description || ''} · ${money(saved.amount, currency)}${saved.categoryName ? ` · ${saved.categoryName}${saved.aiCategorized ? ' (aleasa de AI)' : ''}` : ''}`,
      });
      router.navigate('/tranzactii');
    } catch (e) {
      showMessage('Nu s-a putut salva', e.message);
    } finally {
      setSaving(false);
    }
  };

  return (
    <KeyboardAvoidingView style={{ flex: 1 }} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
      <ScrollView contentContainerStyle={{ padding: 16 }} keyboardShouldPersistTaps="handled">
        <Card>
          <View style={{ flexDirection: 'row' }}>
            <Chip label="Cheltuiala" selected={form.type === 'EXPENSE'} color={COLORS.error}
                  onPress={() => set({ type: 'EXPENSE', categoryId: null })} />
            <Chip label="Venit" selected={form.type === 'INCOME'} color={COLORS.success}
                  onPress={() => set({ type: 'INCOME', categoryId: null })} />
          </View>

          <Text style={styles.label}>Suma</Text>
          <TextInput value={String(form.amount)} onChangeText={(v) => set({ amount: v })} keyboardType="decimal-pad"
                     placeholder="0,00" placeholderTextColor="#9AA5A0" style={[styles.input, styles.amount]} />

          <Text style={styles.label}>Descriere</Text>
          <TextInput value={form.description} onChangeText={(v) => set({ description: v })}
                     placeholder="ex: Kaufland cumparaturi" placeholderTextColor="#9AA5A0" style={styles.input} />

          <Button title="Sugereaza categoria cu AI" icon="robot" variant="secondary" loading={suggesting}
                  onPress={suggest} style={{ marginTop: 10 }} />
          {suggestion ? (
            <Text style={[styles.hint, { color: suggestion.categoryId ? COLORS.success : COLORS.warning }]}>
              {suggestion.categoryId
                ? `Sugestie: ${suggestion.categoryName} (${{ AI: 'model AI', HISTORY: 'din istoricul tau', RULES: 'cuvinte cheie' }[suggestion.source]})`
                : 'Nu am gasit o categorie potrivita, alege manual.'}
            </Text>
          ) : null}

          <Text style={styles.label}>Categorie</Text>
          <View style={styles.wrap}>
            {visibleCategories.map((c) => (
              <Chip key={c.id} label={c.name} color={c.color} selected={form.categoryId === c.id}
                    onPress={() => set({ categoryId: form.categoryId === c.id ? null : c.id })} />
            ))}
          </View>
          {!form.categoryId ? <Text style={styles.hint}>Fara categorie aleasa, serverul o alege automat la salvare.</Text> : null}

          <Text style={styles.label}>Cont</Text>
          <View style={styles.wrap}>
            {accounts.map((a) => (
              <Chip key={a.id} label={`${a.name} (${money(a.balance, a.currency)})`} selected={form.accountId === a.id}
                    onPress={() => set({ accountId: a.id })} />
            ))}
          </View>

          <Text style={styles.label}>Data (AAAA-LL-ZZ)</Text>
          <TextInput value={form.date} onChangeText={(v) => set({ date: v })} style={styles.input} />
        </Card>
        <Button title="Salveaza tranzactia" icon="check" loading={saving} onPress={save} />
      </ScrollView>
    </KeyboardAvoidingView>
  );
}

export default function AddScreen() {
  return <NeedsUser><AddTransaction /></NeedsUser>;
}

const styles = StyleSheet.create({
  label: { color: COLORS.muted, fontSize: 13, marginTop: 14, marginBottom: 6 },
  input: {
    borderWidth: 1, borderColor: COLORS.border, borderRadius: 10, paddingHorizontal: 12, paddingVertical: 10,
    fontSize: 16, backgroundColor: '#fff', color: COLORS.text,
  },
  amount: { fontSize: 24, fontWeight: '700' },
  wrap: { flexDirection: 'row', flexWrap: 'wrap' },
  hint: { color: COLORS.muted, fontSize: 12, marginTop: 6 },
});
