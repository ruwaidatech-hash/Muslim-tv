# Set up Muslim TV with an Android phone

[iPhone](IPHONE.md) · **Android phone** · [Windows computer](WINDOWS.md) · [Using Muslim TV](USING.md) · [Home page](../../README.md)

| | |
|---|---|
| **You need** | An Android phone (Android 8 or newer), the TV and its remote, on the same Wi-Fi |
| **The TV** | Android TV or Google TV with **Android 8 or newer** (see **Settings > System > About**, or **Settings > Device Preferences > About**) |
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

1. On the TV, open **Settings > System > About** (older TVs: **Settings > Device Preferences > About**).
2. Go down to **Android TV OS build** (or **Build**) and press **OK** on the remote **7 times**. The TV says you are a developer. This is
   normal and safe.

<p align="center"><img src="guide/tv/1-build.png" alt="TV Settings, About: the Android TV OS build line, pressed 7 times" width="560"></p>

3. Press **Back** once and open **Developer options**. Look for **Wireless debugging** in that list:

| Your TV has | Usually | Do this |
|---|---|---|
| **Wireless debugging** | Android 13 or newer | Step 3 |
| Only **USB debugging** | Android 8 to 12 | [Step 3 for older TVs](#step-3-for-older-tvs-usb-debugging) |

## Step 3: Wireless debugging and the code

1. In **Developer options**, turn on **Wireless debugging**. If the TV asks, choose **Allow**.

<p align="center"><img src="guide/tv/2-wireless.png" alt="TV Developer options with Wireless debugging switched on" width="560"></p>

2. Open **Wireless debugging** and choose **Pair device with pairing code**. Leave the code on the screen.

<p align="center"><img src="guide/tv/3-code.png" alt="The TV showing a 6-digit pairing code and the IP address and port under it" width="560"></p>

3. On the phone, tap **Yes**.
4. Type the **6-digit code** in box ①. Boxes ② and ③ usually fill in by themselves. If not, copy them from the TV: the
   numbers **before** the `:` go in ②, the numbers **after** it go in ③.
5. Tap **Connect**.

<p align="center"><img src="guide/android/2-code.png" alt="The phone app: boxes for the pairing code, the IP address and the port" width="300"></p>

> **It says "Code accepted" and shows a bar?** On some Wi-Fi the phone has to search for the TV, which can take up to 3
> minutes. To skip the wait, press **Back** once on the TV remote and type the number after the `:` in the **Don't want to
> wait?** box.

Now go to [Step 4](#step-4-choose-and-install).

## Step 3 for older TVs: USB debugging

No cable and no code are needed.

1. In **Developer options** on the TV, turn on **USB debugging**. If the TV asks, choose **OK**.

<p align="center"><img src="guide/tv/2-usb.png" alt="TV Developer options with USB debugging switched on" width="560"></p>

2. On the phone, tap **No, only USB debugging**. The phone finds the TV's address by itself.
3. Tap **Connect**.

<p align="center"><img src="guide/android/2-usb.png" alt="The phone app: turn on USB debugging, the TV's address and Connect" width="300"></p>

4. The TV asks **Allow USB debugging?** Tick **Always allow**, then choose **Allow** or **OK**.

<p align="center"><img src="guide/tv/3-allow.png" alt="The TV asking: Allow USB debugging? with Always allow ticked" width="560"></p>

## Step 4: Choose and install

1. Answer four short questions: your **city**, the **hadith language**, the **Calendar**, and which unused **apps** to keep.
2. Tap **Start setup**. It takes about 5 minutes. Put the TV remote down until it's done.
3. When it says **Muslim TV is on your TV**, press **Home** on the TV remote. If the TV asks about a new card, choose
   **Show card**. Restart the TV once.

<p align="center"><img src="guide/android/3-choose.png" alt="The phone app: your city, the hadith language, the calendar and the apps" width="230"> &nbsp; <img src="guide/android/4-installing.png" alt="The phone app installing Muslim TV" width="230"> &nbsp; <img src="guide/android/5-done.png" alt="The phone app: Muslim TV is on your TV" width="230"></p>

The phone switches the debugging off again by itself. If the TV keeps it on, the phone tells you to switch it off.

Muslim TV is ready. See [Using Muslim TV](USING.md) for the azan voice, the hadith language and more.

## Update or remove Muslim TV

Do **Step 3** again. The phone then asks what you want:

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
| No **Wireless debugging** on the TV | Use [USB debugging](#step-3-for-older-tvs-usb-debugging) instead. |
| "The TV doesn't answer" with USB debugging on | Turn on **Network debugging** or **ADB over network** too, if the TV has it. If not, restart the TV. |
| The TV didn't ask **Allow USB debugging?** | Tap **Connect** again and look at the TV. |

Still stuck? [Ask for help](https://github.com/ruwaidatech-hash/Muslim-tv/issues).
