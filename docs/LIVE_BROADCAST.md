# Live video in Match Centre

The demo Match Centre can display an embeddable YouTube Live broadcast.
The app does not originate video or provide rights to broadcast a match.
Its scoreboard still uses simulated deliveries and will not follow the video.

1. Start your authorized YouTube broadcast and allow embedding.
2. Copy the 11-character video ID from its watch URL.
3. Set the public app setting `LIVE_YOUTUBE_VIDEO_ID` on the backend deployment
   to that ID and redeploy or restart the service.
4. Open [Match Centre](https://krickbuzz-api.onrender.com/matches/demo) and press play.

The video ID is public. An empty or invalid ID leaves the player disconnected.
The setting currently applies to the demo match. A new broadcast with a different
ID requires updating the setting.
