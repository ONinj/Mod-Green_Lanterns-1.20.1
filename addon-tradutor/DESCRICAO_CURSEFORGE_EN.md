# New Lanterns – Ring Translator

**An optional add-on for [New Lanterns](https://www.curseforge.com/minecraft/mc-mods/new-lanterns).** Talk to players from all over the world as if your Power Ring were translating for you.

You speak normally on **Simple Voice Chat**, and everyone hears your real voice. At the same time, a **speech bubble** appears above your head, in the color of your Lantern Corps, with what you said **translated into each player's language**.

## 🗣 How it works
1. You talk on Simple Voice Chat.
2. Your own PC turns your voice into text. **Your audio never leaves your computer**: only the text is sent.
3. The server translates the text with **DeepL** into the language of every player nearby.
4. Each player sees the bubble above your head in **their own language**.

## 🌍 Every Minecraft language
- Choose the language you **speak** and the language you **read** from the same list as Minecraft's language menu.
- Speech recognition understands about **100 languages**.
- DeepL translates about **30 languages**, including English, Portuguese, Spanish, French, German, Italian, Japanese, Korean, Chinese and Russian. Languages DeepL does not cover receive the translation in English.
- Regional versions are respected: Brazilian and European Portuguese, Simplified and Traditional Chinese, US and UK English.

## 💍 Made for New Lanterns
- Bubbles take the **color of your Corps**.
- **Communicator calls (F4):** translated subtitles appear above the caller's hologram, from any distance, even on another planet.
- **The translator screen (` ' ` key):** turn the translator on or off and pick your languages. It uses the **Citadel of Oa** style of New Lanterns, with animated background, glass panels and your Corps' color.
- **Quick switch (` ; ` key):** jump back to your previous speaking language.
- Up to 3 bubbles at once, the newest at the bottom; old ones fade away.
- Only you see, in chat, what the ring understood and how it was translated (this can be turned off).

## 📦 Requirements
Install on the **server and on every player's game**:
- Minecraft **1.20.1** with **Forge 47.x**
- **New Lanterns**
- **Simple Voice Chat**
- **New Lanterns – Ring Translator**

Players without the add-on can still play normally. They just don't see the bubbles, and their speech isn't translated.

## 🔑 Server setup (free)
1. Create a free **DeepL API Free** account at deepl.com/pro-api. It must be the **API** plan, not regular DeepL Pro.
2. Copy your API key. It ends in `:fx`.
3. Start the server once, then stop it.
4. Open `config/lanterna_tradutor-common.toml` and paste the key:
   ```
   chaveDeepL = "your-key:fx"
   ```
5. Start the server again.

The free plan gives **500,000 characters per month**, roughly 12,000 spoken sentences. Repeated phrases are cached and don't use your quota again.

⚠ Never share your DeepL key or this config file.

## ⚙ Good to know
- **File size:** the download is about 180 MB because it includes the offline speech recognition model. Adding languages doesn't make it bigger.
- **Performance:** speech recognition runs on each player's CPU, only while they are talking.
- **Bubble range:** 32 blocks by default, adjustable from 4 to 256 in the config.
- **Versions:** the server and the players must use the same version of the add-on.

## © Copyright & Permissions
New Lanterns – Ring Translator is an independently developed fan-made add-on.
Created and developed by **ONinjaBK**.

You are not allowed to redistribute, reupload, copy, modify or republish this add-on or its original content without prior permission from the creator.

Speech recognition is powered by OpenAI's Whisper model (MIT License). Translation is provided by DeepL; a DeepL account is required, and use of the DeepL API is subject to DeepL's terms.

**Disclaimer:** Green Lantern and all related characters, names, logos and intellectual property belong to their respective owners, including DC Comics. This is an unofficial fan-made project and is not affiliated with, endorsed by or sponsored by DC Comics or Warner Bros. Discovery.
