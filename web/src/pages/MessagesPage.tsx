import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { useSearchParams } from 'react-router';
import { ApiError, get, post } from '../api/client';
import type { Conversation, Message } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import { useLive } from '../components/AlertsContext';

export function MessagesPage() {
  const { t, i18n } = useTranslation();
  const { user } = useAuth();
  const { subscribe } = useLive();
  const [params, setParams] = useSearchParams();
  const [conversations, setConversations] = useState<Conversation[]>([]);
  const [active, setActive] = useState<Conversation | null>(null);
  const [messages, setMessages] = useState<Message[]>([]);
  const [text, setText] = useState('');
  const [peer, setPeer] = useState('');
  const [groupTitle, setGroupTitle] = useState('');
  const [groupMembers, setGroupMembers] = useState('');
  const [error, setError] = useState<string | null>(null);

  const fail = (e: unknown) => setError(e instanceof ApiError ? `${e.code}: ${e.message}` : String(e));
  const reload = useCallback(() => get<Conversation[]>('/api/conversations').then(setConversations).catch(fail), []);

  useEffect(() => {
    void reload();
  }, [reload]);

  const open = useCallback(async (c: Conversation) => {
    setActive(c);
    try {
      const list = await get<Message[]>(`/api/conversations/${c.id}/messages`);
      setMessages(list);
      const unread = list.filter((m) => m.senderId !== user?.id && m.status !== 'READ').map((m) => m.id);
      if (unread.length) await post('/api/messages/receipts', { messageIds: unread.slice(0, 500), status: 'READ' });
    } catch (e) {
      fail(e);
    }
  }, [user?.id]);

  const startDirect = useCallback(
    async (userId: string) => {
      try {
        const c = await post<Conversation>('/api/conversations/direct', { userId });
        await reload();
        await open(c);
      } catch (e) {
        fail(e);
      }
    },
    [open, reload],
  );

  // Arriving from the map card: /messages?peer=P000123
  useEffect(() => {
    const p = params.get('peer');
    if (p) {
      setParams({}, { replace: true });
      void startDirect(p);
    }
  }, [params, setParams, startDirect]);

  useEffect(
    () =>
      subscribe((event, data) => {
        if (event === 'message') {
          const m = data as Message;
          if (m.conversationId === active?.id) {
            setMessages((list) => (list.some((x) => x.id === m.id) ? list : [...list, m]));
            if (m.senderId !== user?.id) void post('/api/messages/receipts', { messageIds: [m.id], status: 'READ' });
          }
          void reload();
        }
        if (event === 'receipt') {
          const r = data as { messageId: string; status: Message['status'] };
          setMessages((list) => list.map((m) => (m.id === r.messageId ? { ...m, status: r.status } : m)));
        }
        if (event === 'conversation') void reload();
      }),
    [subscribe, active?.id, user?.id, reload],
  );

  async function send(e: FormEvent) {
    e.preventDefault();
    if (!active || !text.trim()) return;
    try {
      const m = await post<Message>(`/api/conversations/${active.id}/messages`, {
        clientMessageId: crypto.randomUUID(),
        kind: 'TEXT',
        body: text.trim(),
      });
      setMessages((list) => (list.some((x) => x.id === m.id) ? list : [...list, m]));
      setText('');
    } catch (err) {
      fail(err);
    }
  }

  async function createGroup(e: FormEvent) {
    e.preventDefault();
    try {
      const memberIds = groupMembers.split(',').map((s) => s.trim()).filter(Boolean);
      const c = await post<Conversation>('/api/conversations/group', { title: groupTitle, memberIds });
      setGroupTitle('');
      setGroupMembers('');
      await reload();
      await open(c);
    } catch (err) {
      fail(err);
    }
  }

  return (
    <div className="split">
      <aside className="list">
        <h2>{t('messages.conversations')}</h2>
        <form
          className="row"
          onSubmit={(e) => {
            e.preventDefault();
            if (peer) void startDirect(peer);
          }}
        >
          <input placeholder={t('messages.personnelId')} value={peer} onChange={(e) => setPeer(e.target.value)} />
          <button type="submit">{t('messages.newDirect')}</button>
        </form>
        <form className="stack" onSubmit={createGroup}>
          <input placeholder={t('messages.groupTitle')} value={groupTitle} onChange={(e) => setGroupTitle(e.target.value)} required />
          <input placeholder={t('messages.members')} value={groupMembers} onChange={(e) => setGroupMembers(e.target.value)} required />
          <button type="submit">{t('messages.newGroup')}</button>
        </form>
        {conversations.length === 0 && <p className="muted">{t('common.none')}</p>}
        <ul>
          {conversations.map((c) => (
            <li key={c.id}>
              <button type="button" className={active?.id === c.id ? 'item active' : 'item'} onClick={() => void open(c)}>
                <strong>{c.title}</strong>
                {c.status !== 'ACTIVE' && <span className="badge warn">{c.status === 'PENDING_APPROVAL' ? t('messages.pending') : t('messages.rejected')}</span>}
              </button>
            </li>
          ))}
        </ul>
      </aside>
      <section className="thread">
        {error && (
          <p className="error" onClick={() => setError(null)}>
            {error}
          </p>
        )}
        {active ? (
          <>
            <h2>{active.title}</h2>
            <div className="messages">
              {messages.map((m) => (
                <div key={m.id} className={m.senderId === user?.id ? 'msg mine' : 'msg'}>
                  <small>{m.senderName}</small>
                  <p>{m.body}</p>
                  <small>
                    {new Date(m.createdAt).toLocaleTimeString(i18n.language)}
                    {m.senderId === user?.id && ` · ${t(`messages.${m.status}`)}`}
                  </small>
                </div>
              ))}
            </div>
            <form className="row" onSubmit={send}>
              <input
                aria-label={t('messages.type')}
                placeholder={t('messages.type')}
                value={text}
                onChange={(e) => setText(e.target.value)}
                disabled={active.status !== 'ACTIVE'}
              />
              <button type="submit" disabled={active.status !== 'ACTIVE'}>
                {t('common.send')}
              </button>
            </form>
          </>
        ) : (
          <p className="muted">{t('common.none')}</p>
        )}
      </section>
    </div>
  );
}
