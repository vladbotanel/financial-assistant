import { createContext, useCallback, useContext, useEffect, useRef, useState } from 'react';
import { Platform } from 'react-native';
import AsyncStorage from '@react-native-async-storage/async-storage';
import Constants from 'expo-constants';
import { useFocusEffect } from 'expo-router';
import { Client } from '@stomp/stompjs';
import { api, setBaseUrl } from './api';

const AppContext = createContext(null);

/**
 * Adresa implicita a backend-ului:
 * - in browser: localhost
 * - pe telefon (Expo Go): IP-ul calculatorului pe care ruleaza `npx expo start`, portul 8083
 */
export function defaultServerUrl() {
  if (Platform.OS === 'web') return 'http://localhost:8083';
  const host = Constants.expoConfig?.hostUri?.split(':')[0];
  return host ? `http://${host}:8083` : 'http://192.168.1.100:8083';
}

export function AppProvider({ children }) {
  const [ready, setReady] = useState(false);
  const [serverUrl, setServerUrlState] = useState(defaultServerUrl());
  const [users, setUsers] = useState([]);
  const [usersLoaded, setUsersLoaded] = useState(false);
  const [userId, setUserIdState] = useState(null);
  const [error, setError] = useState(null);
  const [connected, setConnected] = useState(false);
  const [unread, setUnread] = useState(0);
  const [banner, setBanner] = useState(null);
  const updateListeners = useRef(new Set());

  // 1. citim setarile salvate pe telefon
  useEffect(() => {
    (async () => {
      const [savedUrl, savedUser] = await Promise.all([
        AsyncStorage.getItem('serverUrl'),
        AsyncStorage.getItem('userId'),
      ]);
      const url = savedUrl || defaultServerUrl();
      setBaseUrl(url);
      setServerUrlState(url);
      if (savedUser) setUserIdState(Number(savedUser));
      setReady(true);
    })();
  }, []);

  const loadUsers = useCallback(async () => {
    try {
      const list = await api.users();
      setUsers(list);
      setError(null);
      setUserIdState((current) => {
        if (list.some((u) => u.id === current)) return current;
        const first = list[0]?.id ?? null;
        if (first) AsyncStorage.setItem('userId', String(first));
        return first;
      });
    } catch (e) {
      setError(e.message);
    } finally {
      setUsersLoaded(true);
    }
  }, []);

  // 2. dupa ce stim adresa serverului, incarcam utilizatorii
  useEffect(() => {
    if (ready) loadUsers();
  }, [ready, serverUrl, loadUsers]);

  const refreshUnread = useCallback(async () => {
    if (!userId) return;
    try {
      const res = await api.unreadCount(userId);
      setUnread(res.unread ?? 0);
    } catch {
      /* nu blocam aplicatia pentru badge */
    }
  }, [userId]);

  // 3. conexiunea WebSocket (STOMP): notificari + evenimente "s-au schimbat datele"
  useEffect(() => {
    if (!ready || !userId) return undefined;
    refreshUnread();
    const client = new Client({
      brokerURL: serverUrl.replace(/^http/, 'ws') + '/ws',
      reconnectDelay: 5000,
      // workaround-uri necesare pentru WebSocket-ul din React Native
      forceBinaryWSFrames: Platform.OS !== 'web',
      appendMissingNULLonIncoming: Platform.OS !== 'web',
      onConnect: () => {
        setConnected(true);
        client.subscribe(`/topic/users/${userId}/notifications`, (msg) => {
          const notification = JSON.parse(msg.body);
          setBanner({ ...notification, key: Date.now() });
          refreshUnread();
        });
        client.subscribe(`/topic/users/${userId}/updates`, (msg) => {
          const event = JSON.parse(msg.body);
          updateListeners.current.forEach((fn) => fn(event));
        });
      },
      onWebSocketClose: () => setConnected(false),
    });
    client.activate();
    return () => {
      client.deactivate();
      setConnected(false);
    };
  }, [ready, serverUrl, userId, refreshUnread]);

  const saveServerUrl = useCallback(async (url) => {
    const clean = url.trim().replace(/\/+$/, '');
    setBaseUrl(clean);
    setServerUrlState(clean);
    await AsyncStorage.setItem('serverUrl', clean);
  }, []);

  const selectUser = useCallback(async (id) => {
    setUserIdState(id);
    await AsyncStorage.setItem('userId', String(id));
  }, []);

  const onUpdate = useCallback((fn) => {
    updateListeners.current.add(fn);
    return () => updateListeners.current.delete(fn);
  }, []);

  const currentUser = users.find((u) => u.id === userId) || null;

  return (
    <AppContext.Provider value={{
      ready, usersLoaded, serverUrl, saveServerUrl, users, userId, currentUser, selectUser, loadUsers, error,
      connected, unread, refreshUnread, banner, setBanner, onUpdate,
      currency: currentUser?.currency || 'RON',
    }}>
      {children}
    </AppContext.Provider>
  );
}

export function useApp() {
  return useContext(AppContext);
}

/**
 * Reincarca datele unui ecran: cand devine vizibil si cand serverul anunta prin WebSocket ca s-a schimbat ceva.
 */
export function useAutoReload(load) {
  const { onUpdate, userId } = useApp();
  useFocusEffect(useCallback(() => {
    if (userId) load();
  }, [load, userId]));
  useEffect(() => {
    let timer;
    const off = onUpdate(() => {
      clearTimeout(timer);
      timer = setTimeout(load, 300);
    });
    return () => {
      clearTimeout(timer);
      off();
    };
  }, [load, onUpdate]);
}
