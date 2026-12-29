# Set up Muslim TV with a Windows computer

[iPhone](IPHONE.md) · [Android phone](ANDROID.md) · **Windows computer** · [Using Muslim TV](USING.md) · [Home page](../../README.md)

| | |
|---|---|
| **You need** | A Windows computer, the TV and its remote, on the same Wi-Fi |
| **The TV** | Android TV or Google TV with **Android 8 or newer** (see **Settings > System > About**) |
| **Time** | About 15 minutes |

> The TV pictures are drawings. Your TV's menus may look a little different.

## Step 1: Unlock the hidden menu on the TV (only once)

1. On the TV, open **Settings > System > About**.
2. Go down to **Android TV OS build** and press **OK** on the remote **7 times**. The TV says you are a developer. This is
   normal and safe.

<p align="center"><img src="guide/tv/1-build.png" alt="TV Settings, About: the Android TV OS build line, pressed 7 times" width="560"></p>

## Step 2: Turn on USB debugging on the TV

Go to **Settings > System > Developer options** and turn on **USB debugging**. No USB cable is needed.

<p align="center"><img src="guide/tv/2-usb.png" alt="TV Developer options with USB debugging switched on" width="560"></p>

## Step 3: Open Muslim TV Setup on the computer

1. Open the [newest release](https://github.com/ruwaidatech-hash/Muslim-tv/releases/latest) and download **MuslimTV-Setup-v….zip** (about 130 MB).
2. Right-click the zip and choose **Extract All**.
3. Open the new folder and double-click **Muslim TV Setup.exe**.
4. If Windows says it protected your PC, click **More info**, then **Run anyway**.

<p align="center"><img src="guide/windows/1-run-anyway.png" alt="A drawing of the Windows message: click More info, then Run anyway" width="560"></p>

## Step 4: Connect to the TV

1. Click **Find my TV**, then **Connect**.

<p align="center"><img src="guide/windows/2-find.png" alt="Muslim TV Setup on Windows: Find my TV has found the TV, and the Connect button" width="560"></p>

2. The TV asks **Allow USB debugging?** Tick **Always allow** and choose **Allow**.

<p align="center"><img src="guide/tv/3-allow.png" alt="The TV asking to allow USB debugging, with Always allow ticked" width="560"></p>

3. Check your TV's model and click **Next**.

<p align="center"><img src="guide/windows/3-connected.png" alt="Connected: the TV and its model from the tested list" width="560"></p>

## Step 5: Choose and install

1. Tick the apps your family uses, so they stay on. Click **Next**.

<p align="center"><img src="guide/windows/4-apps.png" alt="Apps to keep: a list of apps with tick boxes" width="560"></p>

2. Pick the hadith language, then click **Install**.

<p align="center"><img src="guide/windows/5-choices.png" alt="A few choices: the hadith language, the Hijri date and the Calendar" width="560"></p>

3. Wait about 5 minutes. Don't touch the TV remote until it's done.

<p align="center"><img src="guide/windows/6-installing.png" alt="Installing, with a progress bar" width="560"></p>

## Step 6: Finish on the TV

1. Press **Home**. If the TV asks about a new card, choose **Show card**.
2. Open **Prayer Times** and pick your city. Open **Weather** once and pick it there too.
3. Open **Calendar** and press **Up** to choose your country's holidays.
4. Turn **USB debugging** off again, then click the check button in the setup window.

<p align="center"><img src="guide/windows/7-done.png" alt="Done: the last steps on the TV, and the button that checks USB debugging is off" width="560"></p>

Muslim TV is ready. See [Using Muslim TV](USING.md) for the azan voice, the hadith language and more.

## Update or remove Muslim TV

1. Turn **USB debugging** on again (Step 2).
2. To update, download the [newest release](https://github.com/ruwaidatech-hash/Muslim-tv/releases/latest) into a new folder. To remove, the one you have is fine.
3. Open **Muslim TV Setup.exe**, click **Connect**, and choose what you want:

<p align="center"><img src="guide/windows/8-again.png" alt="Muslim TV is already on this TV: update it, set it up again, or go back" width="560"></p>

| Choose | What happens |
|---|---|
| **Update it to the newest version** | Your apps and choices stay as they are. |
| **Set it up again from the start** | Also lets you pick again which apps are switched off. |
| **Go back to the TV's own Home screen** | Removes Muslim TV. Every app is switched on again. |

4. Turn **USB debugging** off when it's done.

## Something went wrong?

| What you see | What to do |
|---|---|
| "No TV answered" | Check that USB debugging is on and that both are on the same Wi-Fi. Then type the TV's address: it is in the TV's **Settings > Network & Internet**, under your Wi-Fi. |
| "The TV did not answer" | Look at the TV: it may be asking **Allow USB debugging?** Choose **Allow**, then click **Connect** again. |
| "No tested list matches this TV yet" | Download the [newest release](https://github.com/ruwaidatech-hash/Muslim-tv/releases/latest) and try again. If it still says so, ask for help below. |
| "The setup stopped" | The TV may have gone to sleep. Wake it up and run the setup again. |

Still stuck? [Ask for help](https://github.com/ruwaidatech-hash/Muslim-tv/issues). On a Mac or Linux, use [the setup for those](../../muslim-tv/SETUP.md).
