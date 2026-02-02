# APK Installer

Minimal Android app that fetches a JSON list of APKs from your server and lets users download/install them.

## JSON format

```json
[
  {
    "name": "My App",
    "version": "1.2.3",
    "apkUrl": "https://your-server.example.com/apks/my-app.apk"
  }
]
```

## Configure

Update `SERVER_URL` in `MainActivity.kt` to point at your JSON endpoint.
