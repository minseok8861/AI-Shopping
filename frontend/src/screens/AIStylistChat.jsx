import { useEffect, useRef } from 'react';
import { Link } from 'react-router-dom';
import { colorLabel, numberFormat } from '../lib/catalog.js';
import './AIStylistChat.css';

function DodoMessage({ children }) {
  return (
    <div className="ai-chat-message" aria-label="도도">
      <span className="ai-chat-avatar" aria-hidden="true">
        DODO
      </span>
      <div className="ai-chat-bubble">{children}</div>
    </div>
  );
}

export function AIStylistChat({ messages: conversation, isSending, composer, children }) {
  const messages = useRef(null);
  const latestAnswer = conversation.findLast((message) => message.role === 'assistant' && !message.isError);
  const recommendations = latestAnswer?.recommendations ?? [];

  useEffect(() => {
    const log = messages.current;
    if (log) log.scrollTop = log.scrollHeight;
  }, [conversation.length, isSending]);

  return (
    <main className="ai-chat" aria-labelledby="ai-stylist-title">
      {children}
      <section className="ai-chat-panel" aria-label="도도와 대화">
        <header className="ai-chat-heading">
          <h1 id="ai-stylist-title">도도</h1>
          <p>ONDO AI Stylist</p>
        </header>
        <div className="ai-chat-messages" role="log" aria-label="채팅 메시지" ref={messages}>
          <DodoMessage>
            <p>안녕하세요! 저는 도도(DODO)예요.</p>
            <p>오늘은 어떤 스타일을 찾고 계신가요?</p>
          </DodoMessage>
          {conversation.map(({ role, text }, index) => role === 'user' ? (
            <div className="ai-chat-message ai-chat-message-user" aria-label="나" key={index}>
              <p className="ai-chat-bubble">{text}</p>
            </div>
          ) : (
            <DodoMessage key={index}><p>{text.replaceAll('**', '')}</p></DodoMessage>
          ))}
          {isSending && <DodoMessage><p aria-live="polite">도도가 답변을 생각하고 있어요...</p></DodoMessage>}
        </div>
        {composer}
      </section>
      <aside className="ai-chat-recommendation" aria-labelledby="ai-chat-recommendation-title">
        <h2 id="ai-chat-recommendation-title">도도의 추천 코디</h2>
        <div className="ai-chat-recommendation-list" aria-live="polite" aria-busy={isSending}>
          {recommendations.length === 0 ? (
            <p className="ai-chat-occasion">추천할 상품이 선택되면 여기에 보여드릴게요.</p>
          ) : recommendations.map((product) => (
            <article className="ai-chat-product" key={product.variantId}>
              <img src={product.imageUrl} alt={product.productName} />
              <h3>{product.productName}</h3>
              <p>{colorLabel(product.color)} · {product.size}</p>
              <p>{numberFormat.format(product.price)}{product.currency === 'KRW' ? '원' : ` ${product.currency}`}</p>
              <Link className="ui-button ui-button-black ai-chat-products"
                to={`/products/${product.productId}?${new URLSearchParams({ color: product.color })}`}>
                제품 보러 가기
              </Link>
            </article>
          ))}
        </div>
      </aside>
    </main>
  );
}
