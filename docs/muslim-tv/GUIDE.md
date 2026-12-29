# Muslim TV: step-by-step guide

This guide puts Muslim TV on your Android TV or Google TV using your Android phone. You don't need a
computer or a cable, and you don't need to know anything about apps. It takes about 15 minutes.

You can also [download this guide as a PDF](https://github.com/ruwaidatech-hash/Muslim-tv/releases/download/v1.0/MuslimTV-Guide.pdf)
to print it or keep it open on another screen.

**Before you start**

- Your phone and your TV are on the **same Wi-Fi**.
- You have the TV remote in your hand.
- Your TV has **Android 13 or newer** (on the TV: **Settings → System → About**). With Android 8 to 12, use a
  [Windows computer](../../README.md#set-it-up-in-10-minutes-windows) if **Wireless debugging** is missing in Part 2.
- Nothing on your TV is deleted. Apps you don't use are only switched off, and you can bring the TV back to
  how it was at any time ([Part 5](#part-5-update-or-remove-muslim-tv-if-you-change-your-mind)).

---

## Part 1: Put the app on your phone

1. On your Android phone, open this page and tap **MuslimTV-Phone-Setup-v1.0.apk** to download it:
   https://github.com/ruwaidatech-hash/Muslim-tv/releases/latest
2. Open the file when the download finishes.
3. If the phone says it can't install apps from this source, tap **Settings**, turn on **Allow from this
   source**, then go back and tap **Install**.
4. Open **Muslim TV Setup**.

<p align="center"><img src="guide/01-phone-start.png" alt="The first screen of the phone app: Get the TV ready, with three steps." width="300"></p>

---

## Part 2: Get the TV ready (only the first time)

Do this on the TV, with its remote.

1. **Unlock the hidden menu.** Go to **Settings > System > About**. Move down to **Android TV OS build**
   and press **OK** on the remote **7 times**. The TV says "You are now a developer". This is normal and safe.

   <p align="center"><img src="guide/02-tv-build.png" alt="TV Settings, About: the Android TV OS build line, pressed 7 times." width="560"></p>

2. **Turn on Wireless debugging.** Press **Back** once to go to **Settings > System**. Open **Developer
   options**, find **Wireless debugging** and turn it **on**. If the TV asks "Allow wireless debugging on this
   network?", choose **Allow**.

   <p align="center"><img src="guide/03-tv-wireless.png" alt="TV Developer options: Wireless debugging switched on." width="560"></p>

3. **Show the code.** Open **Wireless debugging** and choose **Pair device with pairing code**. The TV shows a
   **6-digit code** and, under it, an **IP address & Port** such as `192.168.1.50:37123`. Leave this on the screen.

   <p align="center"><img src="guide/04-tv-code.png" alt="The TV showing a 6-digit pairing code and the IP address and port under it." width="560"></p>

On the phone, tap **The TV shows a code**.

---

## Part 3: Connect the phone to the TV

<p align="center"><img src="guide/05-phone-code.png" alt="Step 2 on the phone: boxes for the pairing code, the IP address and the port." width="300"></p>

1. Type the **6-digit code** from the TV into box ①.
2. Boxes ② **IP address** and ③ **Port** usually fill in by themselves. If they stay empty, copy them from the
   TV: the numbers **before** the `:` go in ②, the numbers **after** it go in ③.
3. Tap **Connect**. The phone remembers your TV, so next time you only type the code.

> **It says "Code accepted" and shows a bar?** On some Wi-Fi the phone has to search for the TV's
> connection, and the bar shows how far it has got and about how long is left. To skip the wait, press
> **Back** once on the TV remote: the TV shows **IP address & Port**. Type the number after the `:` in the
> **Don't want to wait?** box and tap **Use it**.

> **The code didn't work?** The code changes each time the TV screen opens. Press **Back** on the TV, choose
> **Pair device with pairing code** again, and type the new code.

---

## Part 4: Choose and install

<p align="center"><img src="guide/06-phone-choose.png" alt="Step 3 on the phone: your city, the hadith language, the calendar and the apps to switch off." width="300"></p>

Answer four short questions:

| Question | What to do |
|---|---|
| **Your city** | Tap **Use this phone's location**, or type your city and tap it in the list. This sets the prayer times and the Islamic date. |
| **Hadith** | Choose the language for the hadith. You can change it later on the TV: **Prayer Times**, then **Settings**, then **Hadith language**. |
| **Calendar** | Choose **Yes** to add a calendar with Islamic days and holidays. |
| **Unused apps** | They are switched off, not deleted. Tap **Choose which apps to keep** if you want any of them. |

Tap **Start setup**. It takes about 5 minutes. The TV goes to its Home screen by itself. **Then put the remote down until the phone says it's done.**

<p align="center"><img src="guide/07-phone-installing.png" alt="The phone installing Muslim TV, with a progress bar." width="300"> &nbsp; <img src="guide/08-phone-done.png" alt="The done screen with the last steps on the TV." width="300"></p>

When the phone says **Muslim TV is on your TV**:

1. Press **Home** on the TV remote. If the TV asks about a new app, choose **Show card**.
2. Open **Prayer Times** and check your city's times. **Weather** already shows the same city.
3. Try the remote: **Home**, **Back** and the app buttons.
4. Restart the TV once.

<p align="center"><img src="home.jpg" alt="The Muslim TV home screen: the time, the Islamic date, the next prayer, a hadith and your apps." width="700"></p>

---

## Part 5: Update, or remove Muslim TV if you change your mind

Do **Part 2** (steps 2 and 3) and **Part 3** again. The phone sees Muslim TV is already there and asks what you
want to do:

<p align="center"><img src="guide/09-phone-again.png" alt="The phone asking: update Muslim TV, choose my apps again, or remove Muslim TV." width="300"></p>

| Choose | What happens |
|---|---|
| **Update Muslim TV** | Puts the newest version on the TV. Answer the questions again (city, hadith, calendar); the apps you switched off stay off. |
| **Choose my apps again** | Also lets you pick again which apps are switched off. |
| **Remove Muslim TV** | The TV goes back to how it was: its own home screen, and every app switched on again. |

> Keep the Muslim TV Setup app on your phone. It remembers which apps it switched off, so it can switch exactly
> those back on.

---

## Using Muslim TV

| You want to | Do this |
|---|---|
| Change the azan voice | Open **Prayer Times**, choose the **Settings** button at the top right, then **Azan voices**. Press **OK** to listen and **OK** again to choose. While it plays, **◀ ▶** skip back or forward 15 seconds. |
| Stop the azan | Press any button except volume and ◀ ▶. |
| Skip ahead in the azan | Press **▶** (or **◀** to go back) while it plays. |
| Change the hadith language | Open **Prayer Times**, choose **Settings**, then **Hadith language**. The TV redraws the home-screen pictures in it: keep that window open until it says **Done**. |
| Change your city | Open **Prayer Times**, choose **Settings**, then **Your city**. |
| Hear the azan now, to check it | Open **Prayer Times** and choose the **Test azan** button at the top right. Choose it again to stop. |

<p align="center"><img src="azan-voices.jpg" alt="The azan voices screen: Fajr, regular and Shia voices in groups, A to Z." width="700"></p>

## Something went wrong?

| What you see | What to do |
|---|---|
| The phone can't find the TV | Check both are on the same Wi-Fi (not a "guest" network). Type the IP address and Port from the TV into boxes ② and ③. |
| "Pairing failed" | The code changed. Open **Pair device with pairing code** on the TV again and type the new code. |
| No **Developer options** in Settings | Do Part 2, step 1 again: press OK 7 times on **Android TV OS build**. |
| The TV is a Samsung, LG, Roku or Hisense VIDAA | Muslim TV only works on Android TV and Google TV. |

Questions: [open an issue](https://github.com/ruwaidatech-hash/Muslim-tv/issues).
