# Putting Delver Diorama on the Steam Workshop

Uploading is done with your own Steam account: by the script below, or by hand from Delver's editor.

## With the script

Steam must be running and signed in. The script asks for no name or password: Steam itself uploads, as the
account signed in there.

```powershell
.\tools\upload-workshop.ps1 -Check
```

uploads nothing, and needs no loader's id: it says what would be sent and, once the item exists, what Steam has
for it now and whether it is yours.

```powershell
.\tools\upload-workshop.ps1 -Create -Screenshots
```

is the first upload. It makes the upload folder, makes the item (private, so you can test it before anyone else
sees it), uploads the folder with `workshop\changenotes.txt` as the change notes and `workshop\description.txt`
as the description, and writes the new item's id to `mod\DelverDiorama\modInfo.json`: commit that.

```powershell
.\tools\upload-workshop.ps1
```

is every upload after that; rewrite `workshop\changenotes.txt` first. `-Visibility public` (or `friends`,
`private`) changes who sees the item; without it that stays as it is. `-NoDescription` leaves the description on
Steam alone. `-Screenshots` replaces the item's screenshots with the pictures in `workshop\screenshots`, in the order of
their names (those whose names start with `alt-` are left out); without it they are left alone.
Steam takes no picture of a megabyte or more, so a bigger one goes up as a JPEG made from it; the files here
stay as they are.

`-PageOnly` leaves the mod's files and its change notes as they are and only changes the page, with what else is
given: `-PageOnly -Visibility public` shows the item to everyone, `-PageOnly -Screenshots` replaces its
screenshots.

A YouTube video goes on the page from `workshop\video.txt`, which holds its id (the part after `v=` or
`shorts/` in its address). It is added once, by any upload or `-PageOnly`, and kept when the screenshots are
replaced.

The page tells players to set up Harminoff's Mod Loader. Its Workshop id is kept in one place,
`workshop\loader-id.txt`, and put in for `{LOADER_ID}` in the description and the change notes as they are packaged
(`dist\page`). While that file is empty nothing is uploaded. The loader is to be a required item of this one on Steam
too: Delver's own Steam library cannot set that, so it is done with the loader repository's
`tools\workshop\SetRequired`, or by hand on the item's page (Add/Remove Required Items).

It needs a JDK of version 22 or newer on the path (`java` and `javac`).

The rest of this page is the same by hand.

## Make the upload folder

```powershell
.\tools\package-workshop.ps1
```

It builds the code and writes `dist\DelverDiorama`, a clean copy of `mod\DelverDiorama`, and `dist\page`, the description and
the change notes with the loader's id filled in (not while `workshop\loader-id.txt` is empty).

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
2. **Description**: paste `dist\page\description.txt`.
3. **Change notes** (Change Notes tab > Edit): paste `dist\page\changenotes.txt`. Rewrite `workshop\changenotes.txt` for each update.
4. Add the pictures in `workshop\screenshots`, and a few more of your own.

## Test it as a subscriber

1. Move your own copy out of the way (rename or remove `<Delver>\mods\DelverDiorama`), so the game only sees the
   Workshop copy.
2. Subscribe to your own item, start Delver (with the loader set up), check the mod is on in
   **Manage Mods**, and continue or start a game. The view should be from above, and the message
   "Delver Diorama: F6 for first person, - and = to zoom" should show.

Never tested from a real subscription yet: that the loader finds code in a Workshop folder the same way it does
in `mods\` (Doom Delver's code is loaded that way, so it should).

## Updating later

`.\tools\package-workshop.ps1`, then DelvEdit > Upload Mod to Workshop > pick `dist\DelverDiorama` > **Update Mod**
(never **Create New Mod** again).
