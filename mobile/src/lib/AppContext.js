import { createContext, useCallback, useContext, useEffect, useRef, useState } from 'react';
import { Platform } from 'react-native';
import AsyncStorage from '@react-native-async-storage/async-storage';
import Constants from 'expo-constants';
import { useFocusEffect } from 'expo-router';
import { Client } from '@stomp/stompjs';
import { api, setAuthToken, setBaseUrl, setUnauthorizedHandler } from './api';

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
  const [token, setToken] = useState(null);
  const [user, setUser] = useState(null);
  const [authChecked, setAuthChecked] = useState(false);
  const [error, setError] = useState(null);
  const [connected, setConnected] = useState(false);
  const [unread, setUnread] = useState(0);
  const [banner, setBanner] = useState(null);
  const updateListeners = useRef(new Set());

  // 1. citim setarile salvate pe telefon
  useEffect(() => {
    (async () => {
      const [savedUrl, savedToken] = await Promise.all([
        AsyncStorage.getItem('serverUrl'),
        AsyncStorage.getItem('authToken'),
      ]);
      const url = savedUrl || defaultServerUrl();
      setBaseUrl(url);
      setServerUrlState(url);
      setAuthToken(savedToken);
      setToken(savedToken);
      setReady(true);
    })();
  }, []);

  const clearLogin = useCallback(async () => {
    setAuthToken(null);
    setToken(null);
    setUser(null);
    await AsyncStorage.removeItem('authToken');
  }, []);

  // sesiune expirata -> inapoi la ecranul de login
  useEffect(() => {
    setUnauthorizedHandler(() => { clearLogin(); });
    return () => setUnauthorizedHandler(null);
  }, [clearLogin]);

  /** Verifica tokenul salvat: afla cine e utilizatorul sau il sterge daca nu mai e valid. */
  const checkAuth = useCallback(async () => {
    if (!token) {
      setUser(null);
      setAuthChecked(true);
      return;
    }
    try {
      setUser(await api.me());
      setError(null);
    } catch (e) {
      if (e.status === 401) await clearLogin();
      else setError(e.message);
    } finally {
      setAuthChecked(true);
    }
  }, [token, clearLogin]);

  // 2. dupa ce stim adresa serverului, verificam login-ul
  useEffect(() => {
    if (ready) checkAuth();
  }, [ready, serverUrl, checkAuth]);

  const saveLogin = useCallback(async (res) => {
    setAuthToken(res.token);
    setToken(res.token);
    setUser(res.user);
    setError(null);
    await AsyncStorage.setItem('authToken', res.token);
  }, []);

  const login = useCallback(async (email, password) => {
    await saveLogin(await api.login(email.trim(), password));
  }, [saveLogin]);

  const register = useCallback(async (body) => {
    await saveLogin(await api.register(body));
  }, [saveLogin]);

  const logout = useCallback(async () => {
    try {
      await api.logout();
    } catch {
      /* iesim local chiar daca serverul nu raspunde */
    }
    await clearLogin();
  }, [clearLogin]);

  const userId = user?.id ?? null;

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
    if (!ready || !userId || !token) return undefined;
    refreshUnread();
    const client = new Client({
      brokerURL: serverUrl.replace(/^http/, 'ws') + '/ws',
      reconnectDelay: 5000,
      connectHeaders: { Authorization: `Bearer ${token}` }, // serverul accepta doar clienti autentificati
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
  }, [ready, serverUrl, userId, token, refreshUnread]);

  const saveServerUrl = useCallback(async (url) => {
    const clean = url.trim().replace(/\/+$/, '');
    setBaseUrl(clean);
    setServerUrlState(clean);
    await AsyncStorage.setItem('serverUrl', clean);
  }, []);

  const onUpdate = useCallback((fn) => {
    updateListeners.current.add(fn);
    return () => updateListeners.current.delete(fn);
  }, []);

  return (
    <AppContext.Provider value={{
      ready, authChecked, serverUrl, saveServerUrl, userId, currentUser: user, login, register, logout, checkAuth,
      error, connected, unread, refreshUnread, banner, setBanner, onUpdate,
      currency: user?.currency || 'RON',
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
