# Muslim TV versions

Each version is a [GitHub release](https://github.com/ruwaidatech-hash/Muslim-tv/releases) with its own
`MuslimTV-Setup-v<version>.zip` and `MuslimTV-Phone-Setup-v<version>.apk`; older ones stay there. The number lives in
[`VERSION`](VERSION): the Windows setup and the phone app both read it, show it, and say when GitHub has a newer one.

To release a version: raise `VERSION` (1.0 → 1.1 for new features, 1.0 → 1.0.1 for a fix), add its lines here,
build with `muslim-tv/windows-app/build.py` and `muslim-tv/phone-app`, then make a new release tagged `v<version>`
with the zip and the phone app.

## v1.0

- The Windows setup app: finds the TV, switches off the apps you don't use (never deletes them), installs the home
  screen, Prayer Times, Calendar and Weather, makes the hadith pictures, and can undo it all with Go back.
- A phone app for Android phones that does the same over the TV's Wireless debugging, with no computer
  ([phone-app](phone-app/README.md)). Where the Wi-Fi hides the TV from the phone, the phone searches for it by itself,
  then asks for the IP address & Port the TV shows under the pairing code.
- Prayer Times: the azan at each prayer, the Azan voices screen, and the times worked out on the TV itself when the
  internet is down.
- A simpler Prayer Times menu: your city, whose rules the times follow (picked for your city, with the Asr that goes
  with them), the hadith language, the azan voices and a test azan.
- One hadith language everywhere: the one picked in the setup is used for the home-screen pictures and the Prayer Times
  page, and changing it on the TV (Prayer Times > Settings > Hadith language) changes both. The phone app remembers it.
- Calendar with the Hijri date and public holidays for many countries; Weather.
- The setup shows its version and says when a newer one is out. Each version unzips into its own folder.
- The phone app: the pairing code, IP address and Port in separate boxes (the IP and Port fill in by themselves),
  the TV remembered for next time, and the questions grouped as City, Hadith, Calendar and Unused apps. The city comes
  from the phone's location or a search, and sets the prayer times and the Islamic date (a day after Saudi Arabia in
  Bangladesh, Pakistan and India). A TV that already has Muslim TV gets three clear choices: Update Muslim TV,
  Choose my apps again, or Remove Muslim TV. Fixed: the end of the setup stopped with a "Syntax error in regexp" on phones.
- The phone app's Connect: greyed out while it works, so a second press can't start again with a used code. Where the
  Wi-Fi hides the TV's connection, a bar shows how much is checked and about how long is left, each open port is
  tried as soon as it answers, and a "Don't want to wait?" box takes the Port from the TV's Wireless debugging screen.
- The install starts by taking the TV to its Home screen: left on the Wireless debugging screen, a TV held it up.
- Weather shows the city chosen in the setup (in degrees Fahrenheit in the United States), so it isn't asked again.
- Prayer Times has Settings and Test azan buttons at the top right, instead of keys to remember.
- The hadith source is in the hadith's language (Bangla "সহীহ বুখারী ৪৫০", Urdu, Arabic…), and Bangla and Urdu lines no
  longer clip.
- Azan voices in groups (Fajr, regular, Shia), A to Z, with "Fajr adhan (default)" as the built-in Fajr voice.
  ◀ ▶ skip 15 seconds while a voice is tried and while the azan plays; any other button but volume stops it.
- The Calendar tile says "Calendar" under its picture.
- [Step-by-step guides](../docs/muslim-tv/GUIDE.md) with pictures for all three ways, also as a PDF on the release.
- Set up with an iPhone: the setup app runs on the TV and shows a square code; the iPhone shows the steps.
- The Windows setup finds the lists of 105 TVs it used to miss ("No tested list matches this TV yet").
- The phone setup no longer waits forever when the TV answers very fast.
- The iPhone and Android phone setups also work on TVs with Android 8 to 12, which have no Wireless debugging: they use
  USB debugging over the Wi-Fi (no cable, no code; the TV asks "Allow USB debugging?") and switch it off at the end.
- The home screen and the Weather app show the same weather: the same forecast, words and units.
- The phone setups can update a TV whose own home screen is Android TV's (not Google TV's); before, Update stopped there, and
  Remove (on the PC too) stopped when the TV's list doesn't name its home screen.
