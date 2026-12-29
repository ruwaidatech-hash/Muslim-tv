# Set up Muslim TV with an iPhone

**iPhone** · [Android phone](ANDROID.md) · [Windows computer](WINDOWS.md) · [Using Muslim TV](USING.md) · [Home page](../../README.md)

| | |
|---|---|
| **You need** | An iPhone, the TV and its remote, on the same Wi-Fi |
| **The TV** | Android TV or Google TV with **Android 8 or newer** (see **Settings > System > About**, or **Settings > Device Preferences > About**) |
| **Time** | About 15 minutes |

Nothing from Muslim TV is installed on the iPhone. The app goes on the TV, and the iPhone shows you the steps.

> The TV pictures are drawings. Your TV's menus may look a little different.

## Step 1: Copy the link

On the iPhone, tap the copy button at the right of this box:

```text
https://github.com/ruwaidatech-hash/Muslim-tv/releases/download/tv/tv.apk
```

## Step 2: Get two free apps

1. **On the TV:** open the Play Store, search for **Downloader** (by AFTVnews), install it and open it. If it asks to use
   files, choose **Allow**.
2. **On the iPhone:** get Google's **Google TV** app from the App Store. Open its remote and connect it to the TV.

<p align="center"><img src="guide/iphone/1-tv-downloader.png" alt="The TV Play Store with the Downloader app and its Install button" width="560"></p>

## Step 3: Put Muslim TV Setup on the TV

1. **On the TV:** select the address box in Downloader.
2. **On the iPhone:** open the keyboard in the Google TV remote and paste the link.
3. **On the TV:** check that the link ends with **tv.apk**, then choose **Load**. Wait until the download reaches the end.

<p align="center"><img src="guide/iphone/2-tv-link.png" alt="Downloader on the TV with the link in the box and the Load button" width="560"></p>

4. Choose **Install**, then **Open**.

<p align="center"><img src="guide/iphone/3-tv-install.png" alt="The TV asking to install Muslim TV Setup, with the Install button" width="560"></p>

> **The TV says it isn't allowed?** Choose **Settings**, turn on **Downloader**, press **Back**, and choose **Install** again.

## Step 4: Scan the square code

Open the iPhone's **Camera**, point it at the square code on the TV, and tap the link that appears.

<p align="center"><img src="guide/iphone/4-tv-square-code.png" alt="Muslim TV Setup on the TV: a square code to scan with the phone" width="560"></p>

## Step 5: Connect

The iPhone now shows one step at a time and moves on by itself. The TV opens the right page for you.

1. **Only the first time:** go down to **Android TV OS build** (or **Build**) and press **OK** 7 times. Then press **Back** until you see
   Muslim TV.
2. The iPhone then shows the way for your TV:

### TV with Android 13 or newer: a code

1. Turn on **Wireless debugging** and choose **Pair device with pairing code**.
2. Type the 6 numbers from the TV on the iPhone.

<p align="center"><img src="guide/iphone/5-hidden-menu.png" alt="iPhone: turn on the hidden menu of the TV" width="230"> &nbsp; <img src="guide/iphone/6-show-code.png" alt="iPhone: show the code on the TV" width="230"> &nbsp; <img src="guide/iphone/7-type-code.png" alt="iPhone: type the code from the TV" width="230"></p>

<p align="center"><img src="guide/tv/3-code.png" alt="The TV showing a 6-digit pairing code" width="560"></p>

> **There is no Wireless debugging on your TV?** Tap **There is no Wireless debugging** on the iPhone, and do it this way:

### TV with Android 8 to 12: no code

1. Turn on **USB debugging**. No cable is needed.
2. The TV asks **Allow USB debugging?** Tick **Always allow**, then choose **Allow** or **OK**.

<p align="center"><img src="guide/iphone/6-usb.png" alt="iPhone: turn on USB debugging on the TV and allow it" width="230"></p>

<p align="center"><img src="guide/tv/3-allow.png" alt="The TV asking: Allow USB debugging? with Always allow ticked" width="560"></p>

## Step 6: Choose and install

1. Pick your **city** and the **hadith language**.
2. Tap **Install Muslim TV**. It takes about 5 minutes. Put the TV remote down until it's done.
3. When it says **Muslim TV is ready**, press **Home** on the TV remote.

<p align="center"><img src="guide/iphone/8-choose.png" alt="iPhone: your city and the hadith language" width="230"> &nbsp; <img src="guide/iphone/9-installing.png" alt="iPhone: installing, with a progress bar" width="230"> &nbsp; <img src="guide/iphone/10-ready.png" alt="iPhone: Muslim TV is ready" width="230"></p>

Muslim TV is ready. See [Using Muslim TV](USING.md) for the azan voice, the hadith language and more.

## Update or remove Muslim TV

Open **Muslim TV Setup** on the TV, scan the code again, and choose **Update Muslim TV** or **Remove Muslim TV**. Removing it
brings back the TV's own Home screen and apps.

<p align="center"><img src="guide/iphone/11-again.png" alt="iPhone: update Muslim TV, choose my apps again, or remove Muslim TV" width="300"></p>

## Something went wrong?

| What you see | What to do |
|---|---|
| **404** in Downloader | The link was cut off. It must end with **tv.apk**. Paste it again. |
| "There was a problem parsing the package" | The download is probably not complete. Choose **OK**, delete the file in Downloader (**Files**), and load the link again. Wait until the download reaches the end. Free some space if the TV is almost full. Android 7 or older shows this message too, and can't run Muslim TV. |
| Pasting doesn't work | Type the link with the TV remote. |
| The iPhone page doesn't open | Put the iPhone and the TV on the same Wi-Fi. A guest Wi-Fi often doesn't work. |
| "That code didn't match" | Close the message on the TV, choose **Pair device with pairing code** again, and type the new code. |
| The TV doesn't ask **Allow USB debugging?** | Tap **The TV isn't asking** on the iPhone. |
| "USB debugging is on, but the TV isn't answering" | Turn on **Network debugging** or **ADB over network** too, if the TV has it. If not, restart the TV and open **Muslim TV Setup** on it again. |
| The TV shows another page | Tap **The TV shows something else** on the iPhone. |

Still stuck? [Ask for help](https://github.com/ruwaidatech-hash/Muslim-tv/issues).
