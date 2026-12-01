# Eye Hand (mrsun1234567), Minecraft Forge 1.20.1 boss mod

Ko'p ko'zli binafsha qo'l. Silhouet, 6 ta katta ko'z va orqadagi kichik ko'zlar (qorachig'i aniq ko'ringanlari) namuna rasmdan piksel aniqligida o'lchab olingan (koordinatalar, o'lchamlar, burchaklar). Teri teksturasi namuna rasmning o'zidan. Silliq OBJ model, protsedural animatsiyalar.

- Mod ID: `mrsun1234567` | Package: `com.mrsun.purplehand` | Forge 47.3.0 | Java 17
- Oldingi mod (`mrsun123456`, `com.mrsun.sunboss`) bilan hech narsasi bir xil emas: ID, package, klasslar, entity/item nomlari, UUID'lar, teksturalar.

## Animatsiya (har 10 tick)
- Faqat 6 ta katta ko'z: 0-2 tick yumiladi, 2-4 tick ochiladi, yumuq paytda qarash yo'nalishi almashadi (bir siklda o'ngga, keyingisida chapga). `ViolaAnimator.eyes`
- 5 ta barmoq (2 ta tepada, o'ngda 2 ta, pastki chapda 1 ta) har 10 tickda yangi tomonga egiladi. `ViolaAnimator.fingers`
- Orqadagi kichik ko'zlar qimirlamaydi: bir xil qiya oysimon shakldagi, bir-biriga tegib turgan, disk konturi bo'ylab konsentrik elliptik qatorlarda tartib bilan joylashgan (har ikkinchi qator yarim qadamga siljigan), orqasida qoramtir fon (plate) bor.

## Imkoniyatlar
- Spawn egg: `/give @s mrsun1234567:mrsun1234567_spawn_egg` (binafsha + qora)
- Animatsiyalar: idle, walk, run, attack, slam, beam, roar, vortex, death
- Boss: 400 HP, 12 armor, boss bar, yo'qolmaydi, g'azab fazasi (HP <= 50%)
- Hujumlar: urish, zilzila, 6 ko'zdan nur (Wither + Slowness), hamla, girdob
- Ovozlar: Enderman (ambient, hurt, death), Slime (qadam), Warden (yurak urishi, sonic), Ravager/Dragon (bo'kirish)
- Kubok va loot: nether star, olmos, o'rgimchak ko'zi, ender ko'zi

## JAR olish
1. ZIP ichidagini GitHub repository ildiziga yuklang (`.github` bilan).
2. Actions > "Build JAR" tugagach `mrsun1234567-jar` artifactini yuklab oling va `mods` papkasiga qo'ying.

Model qoidalari: 1 birlik = 1 blok, Y yuqoriga, old = -Z. Materiallar: skin, eyewhite, pupilbig. Burilish nuqtalari `ViolaModelRenderer.RIG`.
