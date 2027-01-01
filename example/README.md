# Example

Downloads 200 made-up pages of 1 MB. Start the server on a computer in the same network:

```sh
dart run tool/server.dart
```

Then give the app its address, such as `http://192.168.1.10:8080`, and start the download. The app also shows the longest time without a new page, so you can see if the phone stopped it in the background.
