import { useEffect, useRef, useState } from 'react';
import { CategoryPanel } from '../components/CategoryPanel.jsx';
import { Header } from '../components/Header.jsx';
import { useCategoryPanel } from '../hooks/useCategoryPanel.js';
import { API_BASE_URL } from '../lib/api.js';
import { AIStylistChat } from './AIStylistChat.jsx';
import './AIStylistScreen.css';

const prompts = [
  '10만원 이하로 데이트룩 골라줘',
  '내 키에 맞는 바지 추천해줘',
  '가지고 있는 옷과 어울리는 아이템 추천해줘',
];

export function AIStylistScreen({ accountActions }) {
  const { activeCategory, toggleCategory, handleCategoryKeyDown } = useCategoryPanel();
  const [prompt, setPrompt] = useState('');
  const [messages, setMessages] = useState([]);
  const [isSending, setIsSending] = useState(false);
  const promptInput = useRef(null);
  const isChatOpen = messages.length > 0;

  useEffect(() => {
    if (isChatOpen) promptInput.current?.focus({ preventScroll: true });
  }, [isChatOpen]);

  function selectPrompt(text) {
    setPrompt(text);
    promptInput.current?.focus();
  }

  async function sendPrompt(event) {
    event.preventDefault();
    const question = prompt.trim();
    if (!question || isSending) return;

    const conversation = [...messages, { role: 'user', text: question }];
    setMessages(conversation);
    setPrompt('');
    setIsSending(true);

    try {
      const response = await fetch(`${API_BASE_URL}/ai-stylist/chat`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          message: question,
          history: messages.filter(({ isError }) => !isError).slice(-20)
            .map(({ role, text }) => ({ role, text })),
        }),
      });
      const result = await response.json().catch(() => ({}));
      if (!response.ok) throw new Error(result.message || '답변을 불러오지 못했어요. 잠시 후 다시 시도해 주세요.');
      setMessages((previous) => [...previous, {
        role: 'assistant', text: result.reply, recommendations: result.recommendations ?? [],
      }]);
    } catch (error) {
      setMessages((previous) => [
        ...previous,
        { role: 'assistant', isError: true, text: error.message || '서버에 연결하지 못했어요. 잠시 후 다시 시도해 주세요.' },
      ]);
    } finally {
      setIsSending(false);
    }
  }

  const composer = (
    <form className="ai-stylist-composer" onSubmit={sendPrompt}>
      <button className="ai-stylist-attach" type="button" aria-label="첨부" disabled>
        <svg
          aria-hidden="true"
          width="18"
          height="18"
          viewBox="0 0 18 18"
          fill="none"
          stroke="currentColor"
          strokeWidth="1.5"
          strokeLinecap="round"
        >
          <path d="M9 1.5v15M1.5 9h15" />
        </svg>
      </button>
      <input
        ref={promptInput}
        className="ai-stylist-input"
        aria-label="도도에게 스타일 질문"
        placeholder="도도에게 스타일을 물어보세요..."
        maxLength={1000}
        value={prompt}
        onChange={(event) => setPrompt(event.target.value)}
      />
      <button
        className="ai-stylist-send"
        type="submit"
        aria-label="질문 보내기"
        disabled={!prompt.trim() || isSending}
      >
        <svg
          aria-hidden="true"
          width="22"
          height="22"
          viewBox="0 0 22 22"
          fill="none"
          stroke="currentColor"
          strokeWidth="3"
          strokeLinecap="round"
          strokeLinejoin="round"
        >
          <path d="M11 19V4M4 11l7-7 7 7" />
        </svg>
      </button>
    </form>
  );

  return (
    <div className="ai-stylist" onKeyDown={handleCategoryKeyDown}>
      <Header
        links={{ best: '/#outfits' }}
        activeCategory={activeCategory}
        onCategoryClick={toggleCategory}
        accountActions={accountActions}
        showUnavailableActions
      />
      {isChatOpen ? (
        <AIStylistChat messages={messages} isSending={isSending} composer={composer}>
          <CategoryPanel activeCategory={activeCategory} />
        </AIStylistChat>
      ) : (
        <main className="ai-stylist-main" aria-labelledby="ai-stylist-title">
          <section className="ai-stylist-welcome">
            <div className="ai-stylist-avatar" aria-hidden="true">
              DODO
            </div>
            <h1 id="ai-stylist-title">안녕하세요! 저는 도도(DODO)예요.</h1>
            <div className="ai-stylist-description">
              <p>오늘은 어떤 스타일을 찾고 계신가요?</p>
              <p>원하는 분위기나 상황을 알려주시면 코디를 추천해 드릴게요.</p>
            </div>
          </section>
          <section className="ai-stylist-prompts" aria-labelledby="ai-stylist-prompts-title">
            <h2 id="ai-stylist-prompts-title">이런 질문으로 시작해 보세요.</h2>
            <ul>
              {prompts.map((text) => (
                <li key={text}>
                  <button
                    className="ai-stylist-prompt"
                    type="button"
                    onClick={() => selectPrompt(text)}
                  >
                    {text}
                    <svg
                      aria-hidden="true"
                      width="14"
                      height="14"
                      viewBox="0 0 14 14"
                      fill="none"
                      stroke="currentColor"
                      strokeWidth="2"
                      strokeLinecap="round"
                      strokeLinejoin="round"
                    >
                      <path d="M2 12 12 2M3.5 2H12v8.5" />
                    </svg>
                  </button>
                </li>
              ))}
            </ul>
          </section>
          {composer}
          <CategoryPanel activeCategory={activeCategory} />
        </main>
      )}
    </div>
  );
}
