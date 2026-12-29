# Set up Muslim TV with an Android phone

[iPhone](IPHONE.md) · **Android phone** · [Windows computer](WINDOWS.md) · [Using Muslim TV](USING.md) · [Home page](../../README.md)

| | |
|---|---|
| **You need** | An Android phone (Android 8 or newer), the TV and its remote, on the same Wi-Fi |
| **The TV** | Android TV or Google TV with **Android 13 or newer** (see **Settings > System > About**). An older one works only if it has **Wireless debugging**; if not, use a [Windows computer](WINDOWS.md) |
| **Time** | About 15 minutes |

> The TV pictures are drawings. Your TV's menus may look a little different.

## Step 1: Put the app on your phone

1. On the phone, open the [newest release](https://github.com/ruwaidatech-hash/Muslim-tv/releases/latest) and download **MuslimTV-Phone-Setup-v….apk** (about 35 MB).
2. Open the file and tap **Install**. If the phone says it can't install apps from this source, tap **Settings**, turn on
   **Allow from this source**, and go back.
3. If Play Protect warns about an unknown app, tap **More details**, then **Install anyway**.
4. Open **Muslim TV Setup**.

<p align="center"><img src="guide/android/1-start.png" alt="The first screen of the phone app: Get the TV ready" width="300"></p>

## Step 2: Unlock the hidden menu on the TV (only once)

1. On the TV, open **Settings > System > About**.
2. Go down to **Android TV OS build** and press **OK** on the remote **7 times**. The TV says you are a developer. This is
   normal and safe.

<p align="center"><img src="guide/tv/1-build.png" alt="TV Settings, About: the Android TV OS build line, pressed 7 times" width="560"></p>

## Step 3: Show the code on the TV

1. Go to **Settings > System > Developer options** and turn on **Wireless debugging**. If the TV asks, choose **Allow**.

<p align="center"><img src="guide/tv/2-wireless.png" alt="TV Developer options with Wireless debugging switched on" width="560"></p>

2. Open **Wireless debugging** and choose **Pair device with pairing code**. Leave the code on the screen.

<p align="center"><img src="guide/tv/3-code.png" alt="The TV showing a 6-digit pairing code and the IP address and port under it" width="560"></p>

## Step 4: Connect the phone

1. On the phone, tap **The TV shows a code**.
2. Type the **6-digit code** in box ①. Boxes ② and ③ usually fill in by themselves. If not, copy them from the TV: the
   numbers **before** the `:` go in ②, the numbers **after** it go in ③.
3. Tap **Connect**.

<p align="center"><img src="guide/android/2-code.png" alt="The phone app: boxes for the pairing code, the IP address and the port" width="300"></p>

> **It says "Code accepted" and shows a bar?** On some Wi-Fi the phone has to search for the TV, which can take up to 3
> minutes. To skip the wait, press **Back** once on the TV remote and type the number after the `:` in the **Don't want to
> wait?** box.

## Step 5: Choose and install

1. Answer four short questions: your **city**, the **hadith language**, the **Calendar**, and which unused **apps** to keep.
2. Tap **Start setup**. It takes about 5 minutes. Put the TV remote down until it's done.
3. When it says **Muslim TV is on your TV**, press **Home** on the TV remote. If the TV asks about a new card, choose
   **Show card**. Restart the TV once.

<p align="center"><img src="guide/android/3-choose.png" alt="The phone app: your city, the hadith language, the calendar and the apps" width="230"> &nbsp; <img src="guide/android/4-installing.png" alt="The phone app installing Muslim TV" width="230"> &nbsp; <img src="guide/android/5-done.png" alt="The phone app: Muslim TV is on your TV" width="230"></p>

The phone switches Wireless debugging off again by itself.

Muslim TV is ready. See [Using Muslim TV](USING.md) for the azan voice, the hadith language and more.

## Update or remove Muslim TV

Do **Step 3** and **Step 4** again. The phone then asks what you want:

<p align="center"><img src="guide/android/6-again.png" alt="The phone app: update Muslim TV, choose my apps again, or remove Muslim TV" width="300"></p>

| Choose | What happens |
|---|---|
| **Update Muslim TV** | Puts the newest version on the TV. The apps you switched off stay off. |
| **Choose my apps again** | Also lets you pick again which apps are switched off. |
| **Remove Muslim TV** | The TV goes back to how it was: its own Home screen, and every app switched on again. |

> Keep the app on your phone. It remembers which apps it switched off, so it can switch exactly those back on.

## Something went wrong?

| What you see | What to do |
|---|---|
| The phone can't find the TV | Check that both are on the same Wi-Fi (not a guest Wi-Fi). Type the IP address and Port from the TV into boxes ② and ③. |
| "Pairing failed" | The code changed. Choose **Pair device with pairing code** on the TV again and type the new code. |
| No **Developer options** in Settings | Do Step 2 again. |
| No **Wireless debugging** on the TV | The TV's Android is too old for a phone setup. Use a [Windows computer](WINDOWS.md). |

Still stuck? [Ask for help](https://github.com/ruwaidatech-hash/Muslim-tv/issues).
