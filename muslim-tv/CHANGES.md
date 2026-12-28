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
- The hadith language picked in the setup is used for the pictures and for the Prayer Times page; the page's can be
  changed from the TV.
- Calendar with the Hijri date and public holidays for many countries; Weather.
- The setup shows its version and says when a newer one is out. Each version unzips into its own folder.
