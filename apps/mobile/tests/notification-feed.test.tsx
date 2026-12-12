import { act, create, type ReactTestRenderer } from 'react-test-renderer';
import { afterEach, expect, it, vi } from 'vitest';
import { SettingsScreen } from '../src/screens/SettingsScreen';
import type { UserDto } from '../src/api/types';

vi.mock('../src/auth/tokenStore', () => ({ tokenStore: { get: async () => 'token' } }));
vi.mock('../src/components/Typography', () => ({ Text: 'Text', TextInput: 'TextInput' }));
afterEach(() => vi.unstubAllGlobals());

it('shows only SENT as unread and removes the badge on READ without extra count requests', async () => {
  const rows = ['PENDING', 'FAILED', 'SENT', 'READ'].map((channelStatus, id) => ({
    id, channelStatus, type: 'EMAIL', title: 'Row ' + id, body: 'Body', createdAt: '2026-11-01T10:00:00Z',
  }));
  const fetchMock = vi.fn(async (url: string) => ({
    ok: true, status: 200, json: async () => url.endsWith('/notifications') ? rows
      : url.endsWith('/notifications/2/read') ? { ...rows[2], channelStatus: 'READ' } : [],
  }));
  vi.stubGlobal('fetch', fetchMock);
  let tree!: ReactTestRenderer;
  await act(async () => {
    tree = create(<SettingsScreen user={{ email: 'test@example.com' } as UserDto} onLogout={vi.fn()} onUserChange={vi.fn()} />);
  });
  const text = () => tree.root.findAllByType('Text' as any).flatMap(node => node.children).join('');
  expect(text()).toContain('новых: 1');
  expect(text().match(/●/g)).toHaveLength(1);
  for (const label of ['Row 0. Ожидает отправки', 'Row 1. Ошибка доставки', 'Row 3. Прочитано']) {
    expect(tree.root.findByProps({ accessibilityLabel: label }).props.onPress).toBeUndefined();
  }
  await act(async () => tree.root.findByProps({ accessibilityLabel: 'Row 2. Отметить прочитанным' }).props.onPress());
  expect(text()).not.toContain('новых:');
  expect(text()).not.toContain('●');
  expect(fetchMock).toHaveBeenCalledTimes(4);
  await act(async () => tree.unmount());
});
