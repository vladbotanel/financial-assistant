import { Pressable, View } from 'react-native';
import { Tabs, router } from 'expo-router';
import { MaterialCommunityIcons } from '@expo/vector-icons';
import { useApp } from '../../lib/AppContext';
import { COLORS } from '../../lib/format';

function icon(name) {
  return ({ color, size }) => <MaterialCommunityIcons name={name} color={color} size={size} />;
}

function HeaderRight() {
  const { connected } = useApp();
  return (
    <View style={{ flexDirection: 'row', alignItems: 'center', marginRight: 14 }}>
      <MaterialCommunityIcons name={connected ? 'access-point' : 'access-point-off'} size={20}
                              color={connected ? '#B9F6CA' : '#FFCDD2'} style={{ marginRight: 16 }} />
      <Pressable onPress={() => router.push('/setari')} hitSlop={10}>
        <MaterialCommunityIcons name="cog" size={22} color="#fff" />
      </Pressable>
    </View>
  );
}

export default function TabsLayout() {
  const { unread } = useApp();
  return (
    <Tabs screenOptions={{
      headerStyle: { backgroundColor: COLORS.primary },
      headerTintColor: '#fff',
      headerRight: () => <HeaderRight />,
      tabBarActiveTintColor: COLORS.primary,
      tabBarLabelStyle: { fontSize: 10 },
      sceneStyle: { backgroundColor: COLORS.background },
    }}>
      <Tabs.Screen name="index" options={{ title: 'Acasa', tabBarIcon: icon('home') }} />
      <Tabs.Screen name="tranzactii" options={{ title: 'Tranzactii', tabBarIcon: icon('swap-vertical') }} />
      <Tabs.Screen name="adauga" options={{ title: 'Adauga', tabBarIcon: icon('plus-circle') }} />
      <Tabs.Screen name="bugete" options={{ title: 'Bugete', tabBarIcon: icon('chart-donut') }} />
      <Tabs.Screen name="asistent" options={{ title: 'Asistent', tabBarIcon: icon('robot-outline') }} />
      <Tabs.Screen name="notificari" options={{
        title: 'Notificari', tabBarIcon: icon('bell'), tabBarBadge: unread > 0 ? unread : undefined,
      }} />
    </Tabs>
  );
}
