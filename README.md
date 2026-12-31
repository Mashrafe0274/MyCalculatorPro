# My Calculator Pro

Basic calculator with big real-calculator keys (brackets, %, ANS,
memory MC/MR/M+/M−, exact BigDecimal arithmetic) plus 63 everyday
tools in 14 categories:

- 💰 টাকা ও বাজার (12) — Loan/EMI, interest, discount, profit/loss,
  detailed Zakat, tax/VAT, tip & split, electricity, fuel, salary,
  unit-price compare
- 🏠 জমি ও নির্মাণ (2) — land, wall construction estimate
- 🎓 পড়াশোনা (5) — percentage, average, ratio, GPA/CGPA, marks & grade
- ❤️ শরীর (8) — BMI, BMR, age, water, birthday, sleep, dog/cat age, steps
- ⚖️ ওজন (4) — weight converter, planet weight, cooking measures, gold
- 📏 দৈর্ঘ্য (3) — length, area, volume converters
- 🌡️ তাপমাত্রা ও শক্তি (3) — temperature, energy/power, pressure
- 👕 Size (4) — shoe, clothing, ring, screen size
- 🧮 গণিত (7) — GCD/LCM, prime, fraction, power & root, factorial,
  number to words, Roman numerals
- ⏱️ সময় (6) — date, time, stopwatch & timer, time/speed converters,
  speed & travel time
- 📝 হিসাবের খাতা (3) — calculation tape, voice হিসাব, bazar list
- 🔬 বিজ্ঞান (3) — thunder distance, earthquake energy, planet age
- 📱 ডিজিটাল (2) — any-to-any currency+crypto converter, data converter
- 📈 Live দাম (1) — gold/silver/remittance live; fuel, electricity,
  LPG, DSE, essentials, cement/rod honest manual last-known prices

Formula page (Menu → 📐 Formula): all 63 tool formulas grouped by
the 14 categories, serial numbers, examples, search, tap to open
the tool. Result cards show result and breakdown only, no formula.

Search (Bangla + English, searches all categories), Favourite,
Recent, History, Dark/Mid/Light/System themes. Back returns to the
previous page; exits only from Home.

Internet is used for GitHub update checks and live currency/crypto
rates (ExchangeRate-API daily fiat rates, CoinGecko public crypto
prices (top 250 by market cap)), cached offline with their date; manual rate override is
available. Prices are information only, not financial advice. Electricity
and construction results are estimates. Voice calculation uses the
phone's own speech recognition.

Design: physical-calculator body — moulded casing/bezel, brand
plate, solar strip, inset LCD panel, raised 3D keys — over a rich
gradient page, category cards, icon-card tool grid, history cards
and floating bottom navigation.

Developer: Md. Mashrafe Fardoush

## Tests
`tests/CalcEngineTest.java` — 525 JVM self-tests for arithmetic,
finance, health, converters, math and the everyday tools.

Every input box shows a small generic example placeholder
(e.g. Obtained marks → "Example: 85") in Bangla/English by language;
the label stays above the box and the example disappears on typing.

Every tool remembers its last inputs, selector choices and result
(local only, on the phone): exit the app, reopen the same tool and
the same calculation is shown and recomputed. Each tool has a Reset
button; Settings can clear all saved inputs. Backup includes saved
inputs only when the user shares a backup. Page/tab/popup/result
transitions are smooth fade/slide with no flicker, and respect the
system reduced-motion setting.
