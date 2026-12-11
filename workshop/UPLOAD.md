# Putting Delver Diorama on the Steam Workshop

Uploading is done by hand, from Delver's editor, with your own Steam account. Nothing here uploads anything.

## Make the upload folder

```powershell
.\tools\package-workshop.ps1
```

It builds the code and writes `dist\DelverDiorama`, a clean copy of `mod\DelverDiorama`.

## First upload

1. Start **DelvEdit** (`DelvEdit.exe` in Delver's folder) with Steam running.
2. **File > Upload Mod to Workshop**.
3. **Pick Mod Folder**: `dist\DelverDiorama`.
4. **Title**: `Delver Diorama`.
5. **Preview Image > Choose Image**: `dist\DelverDiorama\modPreview.png`.
6. **Create New Mod**.
7. The editor writes `modInfo.json`, with the new item's id, into `dist\DelverDiorama`. Copy it to `mod\DelverDiorama` and commit
   it, so later uploads update the same item.

## On the item's Steam page

1. **Visibility: Hidden or Friends-only** at first, so you can test it before anyone else sees it.
2. **Description**: paste `workshop\description.txt`.
3. **Change notes** (Change Notes tab > Edit): paste `workshop\changenotes.txt`. Rewrite that file for each update.
4. Add the pictures in `workshop\screenshots`, and a few more of your own.

## Test it as a subscriber

1. Move your own copy out of the way (rename or remove `<Delver>\mods\DelverDiorama`), so the game only sees the
   Workshop copy.
2. Subscribe to your own item, start Delver (with a code mod loader installed), check the mod is on in
   **Manage Mods**, and continue or start a game. The view should be from above, and the message
   "Delver Diorama: F6 for first person, - and = to zoom" should show.

Never tested from a real subscription yet: that the loader finds code in a Workshop folder the same way it does
in `mods\` (Doom Delver's code is loaded that way, so it should).

## Updating later

`.\tools\package-workshop.ps1`, then DelvEdit > Upload Mod to Workshop > pick `dist\DelverDiorama` > **Update Mod**
(never **Create New Mod** again).
