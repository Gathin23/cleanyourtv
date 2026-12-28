All eight wallpapers are photos from Wikimedia Commons, each under its own licence (CC BY-SA 3.0 or 4.0), not the
repository's MIT licence. `prepare_wallpapers.py` rebuilds them from the originals listed there (it checks each
file's SHA-256). Changes made to the photos: converted to sRGB where the original carries another colour
profile, cropped to 16:9 (the box is in the script), resized to 1920x1080, darkened toward the bottom, the
top-left corner and a little under the top-right buttons so the dock, the clock and the buttons stay
readable, and saved again as JPEG without the original's EXIF or other metadata. Adaptations of the
CC BY-SA pictures stay under CC BY-SA. `wallpapers/captions.txt` keeps each picture's caption and credit; the theme
leaves `wallpaper_captions` off, so nothing is written under the buttons.

- `01-lit-trees.jpg`: "Maison Maizerets with lit Christmas trees at dusk, Quebec City.jpg" by Wilfredo Rodríguez (Wilfredor), CC BY-SA 4.0
  https://commons.wikimedia.org/wiki/File:Maison_Maizerets_with_lit_Christmas_trees_at_dusk,_Quebec_City.jpg
- `02-tree-and-presents.jpg`: "Christmas Tree and Presents.jpg" by Alhill42, CC BY-SA 4.0
  https://commons.wikimedia.org/wiki/File:Christmas_Tree_and_Presents.jpg
- `03-baubles.jpg`: "Weihnachtsbaumkugeln -- 2021 -- 9190.jpg" by Dietmar Rabich, CC BY-SA 4.0
  https://commons.wikimedia.org/wiki/File:Weihnachtsbaumkugeln_--_2021_--_9190.jpg
- `04-christmas-market.jpg`: "Tallinn Christmas Market at night in snow - panoramio.jpg" by jonathan exon, CC BY-SA 3.0
  https://commons.wikimedia.org/wiki/File:Tallinn_Christmas_Market_at_night_in_snow_-_panoramio.jpg
- `05-snowy-town.jpg`: "Schwäbisch Hall in winter.jpg" by Petar Milošević, CC BY-SA 4.0
  https://commons.wikimedia.org/wiki/File:Schw%C3%A4bisch_Hall_in_winter.jpg
- `06-red-ribbon.jpg`: "Dülmen, Königsplatz, Weihnachtsschmuck -- 2022 -- 9531.jpg" by Dietmar Rabich, CC BY-SA 4.0
  https://commons.wikimedia.org/wiki/File:D%C3%BClmen,_K%C3%B6nigsplatz,_Weihnachtsschmuck_--_2022_--_9531.jpg
- `07-striezelmarkt.jpg`: "Dresden, Striezelmarkt -- 2023 -- 9306.jpg" by Dietmar Rabich, CC BY-SA 4.0
  https://commons.wikimedia.org/wiki/File:Dresden,_Striezelmarkt_--_2023_--_9306.jpg
- `08-house-in-lights.jpg`: "Christmas decorations on Burke Drive, Buffalo, New York - 20221220.jpg" by Andre
  Carrotflower, CC BY-SA 4.0
  https://commons.wikimedia.org/wiki/File:Christmas_decorations_on_Burke_Drive,_Buffalo,_New_York_-_20221220.jpg

CC BY-SA 3.0: https://creativecommons.org/licenses/by-sa/3.0/
CC BY-SA 4.0: https://creativecommons.org/licenses/by-sa/4.0/
