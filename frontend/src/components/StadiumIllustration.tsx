/** A decorative, illustrated floodlit cricket ground for the dashboard preview. */
export function StadiumIllustration() {
  return (
    <svg viewBox="0 0 560 190" preserveAspectRatio="xMidYMid slice" className="h-full w-full" aria-hidden="true">
      <defs>
        <linearGradient id="stadium-sky" x2="0" y2="1">
          <stop stopColor="var(--stadium-sky-top, #07172b)" />
          <stop offset="1" stopColor="var(--stadium-sky-bottom, #17433e)" />
        </linearGradient>
        <linearGradient id="stadium-grass" x2="0" y2="1">
          <stop stopColor="var(--stadium-grass-top, #449658)" />
          <stop offset="1" stopColor="var(--stadium-grass-bottom, #123e29)" />
        </linearGradient>
        <radialGradient id="stadium-glow">
          <stop stopColor="#baffdf" stopOpacity=".8" />
          <stop offset="1" stopColor="#5dffbd" stopOpacity="0" />
        </radialGradient>
      </defs>
      <path fill="url(#stadium-sky)" d="M0 0h560v190H0z" />
      <path d="M0 87Q280 22 560 87v50Q280 80 0 137z" fill="#101f30" />
      <path d="M0 94Q280 35 560 94M0 106Q280 48 560 106M0 119Q280 62 560 119" fill="none" stroke="#406477" strokeWidth="2" />
      {/* A packed crowd: small heads and shoulders follow the curved seating tiers. */}
      <g opacity=".9">
        {Array.from({ length: 3 * 112 }, (_, i) => {
          const row = Math.floor(i / 112);
          const seat = i % 112;
          const x = 3 + seat * 5;
          const curve = 31 * Math.pow((x - 280) / 280, 2);
          const y = 43 + curve + row * 8 + (seat % 2) * 1.5;
          const shirts = ["#e4ece4", "#edc970", "#72e69e", "#d88376", "#94b9df", "#b6a5d8"];
          const shirt = shirts[(seat * 7 + row * 3) % shirts.length];
          return (
            <g key={`${row}-${seat}`}>
              <circle cx={x} cy={y} r="1.15" fill="#e8c5a2" />
              <path d={`M${x - 1.7} ${y + 1.4}q1.7-1.1 3.4 0l.6 3.4h-4.6z`} fill={shirt} />
            </g>
          );
        })}
      </g>
      <ellipse cx="280" cy="163" rx="365" ry="60" fill="url(#stadium-grass)" stroke="#55947a" strokeWidth="1.5" />
      <path d="M280 105L110 190h65zM280 105l40 85h62zM280 105l205 85h65z" fill="#a5e58a" opacity=".24" />
      <ellipse cx="280" cy="166" rx="230" ry="40" fill="none" stroke="#83c5a2" strokeOpacity=".5" />
      <path d="M267 124h26l13 53h-52z" fill="#a6a16e" opacity=".8" />
      {/* Tiny animated match scene: bowler delivers, batter swings, ball flies. */}
      <g className="match-player match-bowler" fill="none" stroke="#e9fff2" strokeWidth="3.2" strokeLinecap="round" strokeLinejoin="round">
        <circle cx="211" cy="119" r="4.5" fill="#e9fff2" stroke="none" />
        <path d="M211 125l1 13m0-8l-7 5m7-5l7-8m-7 16l-6 13m6-13l8 12" />
      </g>
      <g className="match-player match-batter" fill="none" stroke="#e9fff2" strokeWidth="3.4" strokeLinecap="round" strokeLinejoin="round">
        <circle cx="333" cy="120" r="5" fill="#e9fff2" stroke="none" />
        <path d="M329 125l-3 15m3-12l-8 8m8-8l9 7m-9 5l-7 15m7-15l8 15" />
        <path d="M329 126q5-6 10-1l1 8-12-1z" fill="#35d17d" stroke="#d8fbe7" strokeWidth="1.5" />
      </g>
      <g className="match-bat-motion">
        <path d="M341 138l16-25 4 2-13 27z" fill="#eacb85" stroke="#fff0bf" strokeWidth="1" />
        <animateTransform attributeName="transform" type="rotate" values="-10 341 138;-10 341 138;34 341 138;-10 341 138;-10 341 138" keyTimes="0;.29;.38;.48;1" dur="4.6s" repeatCount="indefinite" />
      </g>
      <circle className="match-ball-still" cx="281" cy="136" r="2.8" fill="#ef4444" />
      <circle className="match-ball-motion" r="3.2" fill="#ef4444" stroke="#ffe4e6" strokeWidth=".7">
        <animateMotion path="M211 132 Q268 111 329 140 Q389 105 478 62" dur="4.6s" repeatCount="indefinite" rotate="auto" />
      </circle>
      <circle className="match-impact" cx="333" cy="137" r="5" fill="#d7fbe5" />
      {[48, 512].map((x) => (
        <g key={x} className={`stadium-floodlight ${x < 100 ? "floodlight-left" : "floodlight-right"}`}>
          <path d={`M${x - 3} 112l2-77h3l3 77`} fill="#263c49" stroke="#648080" />
          <circle cx={x} cy="33" r="42" fill="url(#stadium-glow)" />
          <rect x={x - 17} y="26" width="34" height="12" rx="3" fill="#b5ffe0" />
          {[0, 1, 2, 3, 4].map((i) => <path key={i} d={`M${x - 13 + i * 6} 28v8`} stroke="#f3fff5" strokeWidth="3" />)}
        </g>
      ))}
    </svg>
  );
}
