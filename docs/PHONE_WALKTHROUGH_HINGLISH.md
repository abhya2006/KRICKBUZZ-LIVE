# KRICKBUZZ LIVE — Phone Walkthrough Notes

Short notes for the project walkthrough. In Hinglish; use your own words and explain anything the reviewer asks you to open in code.

## 30-second intro

> KRICKBUZZ LIVE ek mobile-first cricket match centre hai. React frontend live score, scorecard, predictions, chat aur Ask the Match dikhata hai. Spring Boot har delivery ko PostgreSQL mein sequence number ke saath save karta hai aur WebSocket se fans ko bhejta hai. Reconnect par client apna last sequence bhejta hai, isliye server database se missed deliveries order mein replay karta hai. AI sirf backend se verify kiye match facts par kaam karta hai; provider unavailable ho to app fallback ko AI-generated bolkar present nahi karti.

## System ka simple flow

`Fan phone → Vercel React app → Render Spring Boot API → PostgreSQL`

`Phone ↔ WebSocket ↔ Spring Boot` (score events ke liye direct connection)

`Spring Boot ↔ Redis` (optional wake-up/cache; PostgreSQL hi source of truth)

`Spring Boot → AI provider` (async commentary, moderation, Ask wording; scoreboard is call ka wait nahi karta)

## Reviewer ke common sawal

### Reconnect par ball miss kaise nahi hoti?

Har saved delivery ka match-scoped increasing `seq` hota hai. Browser last processed `seq` rakhta hai. Reconnect par `/ws?matchId=demo&since=<seq>` kholta hai. Backend PostgreSQL se `seq` ke baad ke rows ascending order mein bhejta hai. Redis sirf wake-up deta hai; history database mein hoti hai. Subscriber cursor duplicate ya out-of-order send rokta hai.

### AI score invent kaise nahi karta?

Runs, wickets, overs aur player stats PostgreSQL se backend calculate karta hai. AI ko wahi verified facts diye jaate hain aur uska wording validate hota hai. Unsupported sawal par safe no-data jawab milta hai. Provider rate-limited ho to verified-data fallback aata hai; us fallback ko AI-generated nahi kaha jaata.

### Score ki over calculation kya hai?

Sequence har delivery par badhta hai. Wide/no-ball legal ball count nahi badhate. Overs `legalBalls / 6` aur remainder se bante hain—jaise 7 legal balls = `1.1`, `1.17` nahi. Run rate `runs × 6 / legalBalls` hai.

### Admin security kaise hai?

Signup hamesha FAN banata hai. Password BCrypt se hash hota hai. JWT verify hone ke baad server role check karta hai; admin button hide karna security nahi hai. Admin account backend-only environment values se provision hota hai.

### Predictions aur chat kaise protected hain?

Prediction over start hone se pehle accept hoti hai. Match lock aur unique database index concurrent duplicate rokta hai. Over complete hone par stored deliveries se runs calculate karke points settle hote hain. Chat mein login, 5 messages per 10 seconds rate limit, moderation aur persistent history hai.

### 50 fans ka evidence kya hai?

25 Dec live smoke check mein 50 WebSocket clients ne 4 consecutive deliveries paayi. Max server-adjusted delivery lag **275 ms**, first-to-last fan spread **119 ms**, reconnect replay pass. Ye point-in-time 50-client result hai—100, 250, 500 ya 100,000 fans ka proof nahi.

### 100,000 fans par pehle kya pressure aayega?

WebSocket memory/file descriptors, har connection par writes, PostgreSQL read/connection pool aur single simulator/worker throughput. Agla step measured multi-instance load test, ek simulator leader, Redis wake-ups, bounded fanout aur PostgreSQL capacity tuning hoga. Abhi public 50-client pass ko 100,000 capacity claim nahi karna.

## Jo limitation seedha batani hai

- Live AI providers par `429` quota response dekha gaya. Ask the Match verified stats fallback deta hai; genuine AI wording quota available hone par hi confirm hoti hai.
- Production FAN login aur chat/prediction writes is live check mein nahi chalaye, kyunki disposable test account available nahi tha. Automated integration tests cover these paths.
- Redis multi-instance design/tooling hai, lekin public two-instance load result claim nahi hai.
- Demo squads/simulator actual professional match feed nahi hain. Real match manual scoring/roster entry se aata hai.

## AI tools ke baare mein honest jawab

> Maine OpenAI Codex ko coding assistant ke roop mein use kiya. Maine features ko tests aur live checks se verify kiya, aur architecture/reconnect/security decisions explain kar sakta hoon. Runtime par AI provider keys backend secrets mein hain; React ko keys nahi milti.

Rules AI tools allow karte hain, lekin walkthrough mein wahi claim karo jo tum samajhkar explain kar sakte ho. Agar koi doosra human contributor ne submission ka kaam kiya ho, solo-only rule ko verify karo.

## Phone par quick revision order

1. 30-second intro
2. Reconnect: `last seq → PostgreSQL replay → ordered WebSocket events`
3. AI grounding: `database facts → constrained wording → safe fallback`
4. Security: `BCrypt + JWT + server-side FAN/ADMIN`
5. Evidence and limitations: `50 clients measured; AI quota limited; larger scale unproven`

Full diagrams and implementation links: [ARCHITECTURE.md](../ARCHITECTURE.md), [API.md](API.md), [README.md](../README.md).
