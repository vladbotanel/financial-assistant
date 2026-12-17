import { useEffect, useRef, useState } from 'react';
import {
  ActivityIndicator, FlatList, KeyboardAvoidingView, Platform, Pressable, ScrollView, StyleSheet, Text, TextInput, View,
} from 'react-native';
import AsyncStorage from '@react-native-async-storage/async-storage';
import { MaterialCommunityIcons } from '@expo/vector-icons';
import { api } from '../../lib/api';
import { useApp } from '../../lib/AppContext';
import { confirmAsync } from '../../lib/dialogs';
import { COLORS } from '../../lib/format';
import NeedsUser from '../../components/NeedsUser';

const SUGGESTIONS = [
  'Cat am cheltuit luna asta?',
  'Pe ce cheltui cei mai multi bani?',
  'Ma incadrez in bugete?',
  'Cum pot economisi mai mult?',
  '/summary',
  '/usage',
];

const storageKey = (userId) => `chat:${userId}`;

/**
 * Chat cu asistentul financiar (modelul AI local). Modelul primeste datele utilizatorului (solduri, bugete,
 * cheltuieli) de la backend, iar aplicatia trimite la fiecare mesaj si istoricul conversatiei.
 * Conversatia se pastreaza pe telefon (AsyncStorage), separat pentru fiecare utilizator.
 */
export default function AssistantScreen() {
  const { userId } = useApp();
  const [messages, setMessages] = useState([]);
  const [input, setInput] = useState('');
  const [sending, setSending] = useState(false);
  const [usage, setUsage] = useState(null);
  const [aiStatus, setAiStatus] = useState(null);
  const listRef = useRef(null);
  const currentUser = useRef(userId);
  currentUser.current = userId;

  // la schimbarea utilizatorului incarcam conversatia lui
  useEffect(() => {
    if (!userId) return;
    setUsage(null);
    AsyncStorage.getItem(storageKey(userId))
      .then((saved) => setMessages(saved ? JSON.parse(saved) : []))
      .catch(() => setMessages([]));
  }, [userId]);

  useEffect(() => {
    api.aiStatus().then(setAiStatus).catch(() => setAiStatus(null));
  }, []);

  function save(next, owner = userId) {
    // un raspuns care soseste dupa ce s-a schimbat utilizatorul se salveaza la cel care a intrebat, dar nu se afiseaza
    if (owner === currentUser.current) setMessages(next);
    if (owner) AsyncStorage.setItem(storageKey(owner), JSON.stringify(next.slice(-50))).catch(() => {});
  }

  async function send(text = input) {
    const message = text.trim();
    if (!message || sending) return;
    const history = messages.filter((m) => !m.error).map(({ role, content }) => ({ role, content }));
    const withQuestion = [...messages, { id: Date.now(), role: 'user', content: message }];
    save(withQuestion);
    setInput('');
    setSending(true);
    const owner = userId;
    try {
      const res = await api.chat({ userId: owner, message, history });
      if (owner === currentUser.current) setUsage(res);
      save([...withQuestion, { id: Date.now() + 1, role: 'assistant', content: res.reply }], owner);
    } catch (e) {
      save([...withQuestion, { id: Date.now() + 1, role: 'assistant', content: e.message, error: true }], owner);
    } finally {
      setSending(false);
    }
  }

  async function clear() {
    if (!messages.length) return;
    if (await confirmAsync('Conversatie noua', 'Stergi conversatia de pana acum?', 'Sterge')) {
      save([]);
      setUsage(null);
    }
  }

  const online = aiStatus?.available;
  const percent = usage ? Math.round((usage.contextUsed / usage.contextSize) * 100) : 0;

  return (
    <NeedsUser>
      <KeyboardAvoidingView style={{ flex: 1 }} behavior={Platform.OS === 'ios' ? 'padding' : undefined}
                            keyboardVerticalOffset={90}>
        <View style={styles.topBar}>
          <MaterialCommunityIcons name="robot-outline" size={18} color={COLORS.primary} />
          <Text style={styles.topText} numberOfLines={1}>
            {aiStatus ? `Model: ${aiStatus.model}${online === false ? ' (oprit)' : ''}` : 'Asistent financiar AI'}
          </Text>
          <Pressable onPress={clear} hitSlop={10} style={styles.newChat} disabled={!messages.length || sending}>
            <MaterialCommunityIcons name="message-plus-outline" size={18}
                                    color={messages.length ? COLORS.primary : COLORS.border} />
            <Text style={[styles.newChatText, !messages.length && { color: COLORS.border }]}>Nou</Text>
          </Pressable>
        </View>

        <FlatList
          ref={listRef}
          data={messages}
          keyExtractor={(m) => String(m.id)}
          contentContainerStyle={{ padding: 12, flexGrow: 1 }}
          onContentSizeChange={() => listRef.current?.scrollToEnd({ animated: true })}
          ListEmptyComponent={<Welcome onPick={send} />}
          renderItem={({ item }) => <Bubble message={item} />}
          ListFooterComponent={sending ? (
            <View style={[styles.bubble, styles.botBubble, styles.typing]}>
              <ActivityIndicator size="small" color={COLORS.primary} />
              <Text style={{ color: COLORS.muted, marginLeft: 8 }}>Asistentul se gandeste...</Text>
            </View>
          ) : null}
        />

        {messages.length > 0 ? (
          <ScrollView horizontal showsHorizontalScrollIndicator={false} style={styles.quickRow}
                      contentContainerStyle={{ paddingHorizontal: 12 }} keyboardShouldPersistTaps="handled">
            {SUGGESTIONS.map((s) => (
              <Pressable key={s} onPress={() => send(s)} disabled={sending} style={[styles.quick, sending && { opacity: 0.5 }]}>
                <Text style={styles.quickText}>{s}</Text>
              </Pressable>
            ))}
          </ScrollView>
        ) : null}

        <View style={styles.inputBar}>
          <TextInput
            style={styles.input}
            value={input}
            onChangeText={setInput}
            placeholder="Intreaba ceva despre banii tai..."
            placeholderTextColor="#9AA5A0"
            multiline
            editable={!sending}
            onSubmitEditing={() => send()}
            submitBehavior="submit"
            onKeyPress={(e) => {
              // in browser: Enter trimite, Shift+Enter face rand nou
              if (Platform.OS === 'web' && e.nativeEvent.key === 'Enter' && !e.nativeEvent.shiftKey) {
                e.preventDefault();
                send();
              }
            }}
            returnKeyType="send"
          />
          <Pressable onPress={() => send()} disabled={!input.trim() || sending}
                     style={[styles.sendButton, (!input.trim() || sending) && { opacity: 0.4 }]}>
            <MaterialCommunityIcons name="send" size={20} color="#fff" />
          </Pressable>
        </View>
        {usage ? (
          <View style={styles.usage}>
            <View style={styles.usageTrack}>
              <View style={{ width: `${Math.min(100, percent)}%`, height: 3,
                             backgroundColor: percent > 80 ? COLORS.warning : COLORS.primary }} />
            </View>
            <Text style={styles.usageText}>Context: {usage.contextUsed} / {usage.contextSize} tokeni ({percent}%)</Text>
          </View>
        ) : null}
      </KeyboardAvoidingView>
    </NeedsUser>
  );
}

function Welcome({ onPick }) {
  return (
    <View style={styles.welcome}>
      <View style={styles.avatarBig}>
        <MaterialCommunityIcons name="robot-happy-outline" size={40} color={COLORS.primary} />
      </View>
      <Text style={styles.welcomeTitle}>Salut! Sunt asistentul tau financiar.</Text>
      <Text style={styles.welcomeText}>
        Vad conturile, bugetele si cheltuielile tale, asa ca ma poti intreba orice despre ele.
      </Text>
      <View style={styles.suggestions}>
        {SUGGESTIONS.slice(0, 4).map((s) => (
          <Pressable key={s} onPress={() => onPick(s)} style={styles.suggestion}>
            <MaterialCommunityIcons name="chat-question-outline" size={16} color={COLORS.primary} />
            <Text style={styles.suggestionText}>{s}</Text>
          </Pressable>
        ))}
      </View>
      <Text style={styles.hint}>/summary rezuma conversatia, /usage arata cat context s-a folosit.</Text>
    </View>
  );
}

function Bubble({ message }) {
  const mine = message.role === 'user';
  return (
    <View style={[styles.row, mine && { justifyContent: 'flex-end' }]}>
      {!mine ? (
        <View style={[styles.avatar, message.error && { backgroundColor: '#FDECEA' }]}>
          <MaterialCommunityIcons name={message.error ? 'alert-circle-outline' : 'robot-outline'} size={16}
                                  color={message.error ? COLORS.error : COLORS.primary} />
        </View>
      ) : null}
      <View style={[styles.bubble, mine ? styles.userBubble : styles.botBubble, message.error && styles.errorBubble]}>
        {mine ? <Text style={{ color: '#fff', fontSize: 15 }}>{message.content}</Text> : <Markdown text={message.content} />}
      </View>
    </View>
  );
}

/** Markdown minimal, cat raspunde modelul de obicei: **ingrosat**, *italic* si liste cu "*" sau "-". */
function Markdown({ text }) {
  const lines = String(text ?? '').replace(/\n{3,}/g, '\n\n').split('\n');
  return (
    <View>
      {lines.map((line, i) => {
        const bullet = /^\s*[*-]\s+/.test(line);
        const content = bullet ? line.replace(/^\s*[*-]\s+/, '') : line.replace(/^#+\s*/, '');
        return (
          <Text key={i} style={[styles.botText, bullet && { paddingLeft: 10 }]}>
            {bullet ? '•  ' : ''}{inline(content)}
          </Text>
        );
      })}
    </View>
  );
}

function inline(text) {
  return text.split(/(\*\*[^*]+\*\*|\*[^*]+\*)/g).filter(Boolean).map((part, i) => {
    if (part.startsWith('**') && part.endsWith('**')) return <Text key={i} style={{ fontWeight: '700' }}>{part.slice(2, -2)}</Text>;
    if (part.length > 2 && part.startsWith('*') && part.endsWith('*')) return <Text key={i} style={{ fontStyle: 'italic' }}>{part.slice(1, -1)}</Text>;
    return part;
  });
}

const styles = StyleSheet.create({
  topBar: {
    flexDirection: 'row', alignItems: 'center', paddingHorizontal: 14, paddingVertical: 8,
    backgroundColor: COLORS.card, borderBottomWidth: 1, borderBottomColor: COLORS.border,
  },
  topText: { flex: 1, marginLeft: 6, color: COLORS.muted, fontSize: 13 },
  newChat: { flexDirection: 'row', alignItems: 'center' },
  newChatText: { color: COLORS.primary, marginLeft: 4, fontWeight: '600' },
  row: { flexDirection: 'row', alignItems: 'flex-end', marginBottom: 10 },
  avatar: {
    width: 28, height: 28, borderRadius: 14, backgroundColor: COLORS.primaryLight,
    alignItems: 'center', justifyContent: 'center', marginRight: 6,
  },
  bubble: { maxWidth: '82%', borderRadius: 16, paddingHorizontal: 12, paddingVertical: 9 },
  userBubble: { backgroundColor: COLORS.primary, borderBottomRightRadius: 4 },
  botBubble: { backgroundColor: COLORS.card, borderBottomLeftRadius: 4, borderWidth: 1, borderColor: COLORS.border },
  errorBubble: { backgroundColor: '#FDECEA', borderColor: '#F5C6CB' },
  botText: { color: COLORS.text, fontSize: 15, lineHeight: 21 },
  typing: { flexDirection: 'row', alignItems: 'center', alignSelf: 'flex-start', marginLeft: 34 },
  welcome: { flex: 1, alignItems: 'center', justifyContent: 'center', paddingHorizontal: 16 },
  avatarBig: {
    width: 72, height: 72, borderRadius: 36, backgroundColor: COLORS.primaryLight,
    alignItems: 'center', justifyContent: 'center', marginBottom: 12,
  },
  welcomeTitle: { fontSize: 18, fontWeight: '700', color: COLORS.text, textAlign: 'center' },
  welcomeText: { color: COLORS.muted, textAlign: 'center', marginTop: 6, marginBottom: 16 },
  suggestions: { alignSelf: 'stretch' },
  suggestion: {
    flexDirection: 'row', alignItems: 'center', backgroundColor: COLORS.card, borderWidth: 1,
    borderColor: COLORS.border, borderRadius: 12, padding: 12, marginBottom: 8,
  },
  suggestionText: { marginLeft: 8, color: COLORS.text },
  hint: { color: COLORS.muted, fontSize: 12, marginTop: 8, textAlign: 'center' },
  quickRow: { flexGrow: 0, paddingVertical: 6 },
  quick: {
    borderWidth: 1, borderColor: COLORS.border, backgroundColor: COLORS.card, borderRadius: 16,
    paddingHorizontal: 12, paddingVertical: 6, marginRight: 8,
  },
  quickText: { fontSize: 13, color: COLORS.text },
  inputBar: {
    flexDirection: 'row', alignItems: 'flex-end', paddingHorizontal: 10, paddingVertical: 8,
    backgroundColor: COLORS.card, borderTopWidth: 1, borderTopColor: COLORS.border,
  },
  input: {
    flex: 1, maxHeight: 110, minHeight: 42, borderWidth: 1, borderColor: COLORS.border, borderRadius: 21,
    paddingHorizontal: 14, paddingTop: 10, paddingBottom: 10, fontSize: 15, color: COLORS.text,
    backgroundColor: COLORS.background,
  },
  sendButton: {
    width: 42, height: 42, borderRadius: 21, backgroundColor: COLORS.primary,
    alignItems: 'center', justifyContent: 'center', marginLeft: 8,
  },
  usage: { backgroundColor: COLORS.card, paddingHorizontal: 14, paddingBottom: 6 },
  usageTrack: { height: 3, backgroundColor: COLORS.border, borderRadius: 2, overflow: 'hidden' },
  usageText: { fontSize: 11, color: COLORS.muted, marginTop: 3 },
});
