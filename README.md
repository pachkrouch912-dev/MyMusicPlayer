# My Music Player (Offline)

A simple Android offline music player starter project. It has no advertising SDKs,
does not need internet access to scan or play local music, and uses Android's
MediaStore to list audio files.

## Build with GitHub Actions

1. Create a new empty GitHub repository, for example `MyMusicPlayer`.
2. Upload all files and folders from this project to the repository root.
3. Open the **Actions** tab and enable GitHub Actions if GitHub asks.
4. Select **Build My Music Player APK** and press **Run workflow**.
5. When the run finishes, open it and download the artifact named
   `My-Music-Player-APK`.
6. Extract the ZIP and install `app-debug.apk` on your Android phone.

## Notes

- The app asks for permission to read audio files.
- This starter version includes local song listing, play/pause, next/previous,
  and a foreground playback service with a notification.
- No ad network or analytics SDK is included.
- This is an initial version. Test it on your phone before relying on it.
