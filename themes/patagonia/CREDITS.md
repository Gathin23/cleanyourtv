All eight wallpapers are photos of Chilean Patagonia from Wikimedia Commons, each under its own licence (CC BY 2.0,
CC BY-SA 3.0 or CC BY-SA 4.0), not the repository's MIT licence. `prepare_wallpapers.py` rebuilds them from the
originals listed there (it checks each file's SHA-256). Changes made to the photos: converted to sRGB where the
original carries another colour profile, cropped to 16:9 (the box is in the script), resized to 1920x1080, darkened
toward the bottom, the top-left corner and a little under the top-right buttons so the dock, the clock and the
buttons stay readable, and saved again as JPEG without the original's EXIF or other metadata. Adaptations of the
CC BY-SA pictures stay under CC BY-SA. `wallpapers/captions.txt` keeps each picture's place and credit; the theme
leaves `wallpaper_captions` off, so nothing is written under the buttons.

- `01-paine-sunrise.jpg`: "Sunrise at the End of the Earth (15628242938).jpg" by Christopher Michel, CC BY 2.0
  https://commons.wikimedia.org/wiki/File:Sunrise_at_the_End_of_the_Earth_(15628242938).jpg
- `02-towers-at-sunrise.jpg`: "Torres del paine at sunrise.jpg" by Winky from Oxford, UK, CC BY 2.0
  https://commons.wikimedia.org/wiki/File:Torres_del_paine_at_sunrise.jpg
- `03-lake-pehoe.jpg`: "Amancer en Lago Pehoé.jpg" by Mpazmarzolo, CC BY-SA 4.0
  https://commons.wikimedia.org/wiki/File:Amancer_en_Lago_Peho%C3%A9.jpg
- `04-grey-glacier.jpg`: "Glaciar Grey tras desprendimiento en 2017.jpg" by Luchomunozm, CC BY-SA 4.0
  https://commons.wikimedia.org/wiki/File:Glaciar_Grey_tras_desprendimiento_en_2017.jpg
- `05-marble-chapel.jpg`: "Capilla de Marmol 2017.jpg" by Sissssou, CC BY-SA 4.0
  https://commons.wikimedia.org/wiki/File:Capilla_de_Marmol_2017.jpg
- `06-marble-cathedral.jpg`: "Catedral de Mármol en Lago General Carrera.jpg" by Nicolás Lara, CC BY-SA 3.0
  https://commons.wikimedia.org/wiki/File:Catedral_de_M%C3%A1rmol_en_Lago_General_Carrera.jpg
- `07-cerro-castillo.jpg`: "Cerro Castillo, Aysén..JPG" by Felipe.Alarcon, CC BY-SA 3.0
  https://commons.wikimedia.org/wiki/File:Cerro_Castillo,_Ays%C3%A9n..JPG
- `08-laguna-amarga.jpg`: "Amanecer en Laguna Amarga 1.jpg" by Mpazmarzolo, CC BY-SA 4.0
  https://commons.wikimedia.org/wiki/File:Amanecer_en_Laguna_Amarga_1.jpg
