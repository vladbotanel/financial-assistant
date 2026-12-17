import { ActivityIndicator, Pressable, StyleSheet, Text, View } from 'react-native';
import { MaterialCommunityIcons } from '@expo/vector-icons';
import { COLORS } from '../lib/format';

export function Card({ title, icon, right, children, style }) {
  return (
    <View style={[styles.card, style]}>
      {title ? (
        <View style={styles.cardHeader}>
          {icon ? <MaterialCommunityIcons name={icon} size={20} color={COLORS.primary} style={{ marginRight: 8 }} /> : null}
          <Text style={styles.cardTitle}>{title}</Text>
          <View style={{ flex: 1 }} />
          {right}
        </View>
      ) : null}
      {children}
    </View>
  );
}

export function ProgressBar({ percent, color = COLORS.primary, height = 8 }) {
  return (
    <View style={[styles.track, { height }]}>
      <View style={{ width: `${Math.max(0, Math.min(100, percent))}%`, backgroundColor: color, height, borderRadius: height / 2 }} />
    </View>
  );
}

export function Button({ title, onPress, icon, variant = 'primary', loading, disabled, style }) {
  const filled = variant === 'primary';
  return (
    <Pressable
      onPress={onPress}
      disabled={disabled || loading}
      style={({ pressed }) => [
        styles.button,
        filled ? { backgroundColor: COLORS.primary } : { backgroundColor: COLORS.primaryLight },
        (pressed || disabled) && { opacity: 0.6 },
        style,
      ]}>
      {loading ? (
        <ActivityIndicator color={filled ? '#fff' : COLORS.primary} />
      ) : (
        <>
          {icon ? <MaterialCommunityIcons name={icon} size={18} color={filled ? '#fff' : COLORS.primary} style={{ marginRight: 6 }} /> : null}
          <Text style={[styles.buttonText, { color: filled ? '#fff' : COLORS.primary }]}>{title}</Text>
        </>
      )}
    </Pressable>
  );
}

/** Buton mic selectabil (folosit pentru tip, cont, categorie). */
export function Chip({ label, selected, onPress, color = COLORS.primary }) {
  return (
    <Pressable
      onPress={onPress}
      style={[styles.chip, selected ? { backgroundColor: color, borderColor: color } : { borderColor: COLORS.border }]}>
      <Text style={{ color: selected ? '#fff' : COLORS.text, fontSize: 13 }}>{label}</Text>
    </Pressable>
  );
}

export function Loading() {
  return <ActivityIndicator style={{ marginTop: 40 }} size="large" color={COLORS.primary} />;
}

export function ErrorBox({ message, onRetry }) {
  return (
    <View style={styles.error}>
      <Text style={{ color: COLORS.error, marginBottom: onRetry ? 10 : 0 }}>{message}</Text>
      {onRetry ? <Button title="Reincearca" variant="secondary" onPress={onRetry} /> : null}
    </View>
  );
}

export function Empty({ text }) {
  return <Text style={{ color: COLORS.muted, paddingVertical: 8 }}>{text}</Text>;
}

const styles = StyleSheet.create({
  card: {
    backgroundColor: COLORS.card,
    borderRadius: 14,
    padding: 16,
    marginBottom: 14,
    borderWidth: 1,
    borderColor: COLORS.border,
  },
  cardHeader: { flexDirection: 'row', alignItems: 'center', marginBottom: 10 },
  cardTitle: { fontSize: 16, fontWeight: '600', color: COLORS.text },
  track: { backgroundColor: '#E8ECEA', borderRadius: 4, overflow: 'hidden' },
  button: {
    flexDirection: 'row', alignItems: 'center', justifyContent: 'center',
    paddingVertical: 12, paddingHorizontal: 16, borderRadius: 10,
  },
  buttonText: { fontWeight: '600', fontSize: 15 },
  chip: { borderWidth: 1, borderRadius: 16, paddingVertical: 6, paddingHorizontal: 12, marginRight: 8, marginBottom: 8 },
  error: { backgroundColor: '#FDECEA', borderRadius: 10, padding: 14, margin: 16 },
});
