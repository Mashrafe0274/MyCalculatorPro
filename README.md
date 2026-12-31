# My Calculator Pro

Basic calculator with big real-calculator keys (brackets, %, ANS,
memory MC/MR/M+/M−, exact BigDecimal arithmetic) plus 49 everyday
tools in 8 categories:

- 💰 টাকা ও বাজার (14) — Loan/EMI with month-by-month schedule,
  interest, discount (with reverse), profit/loss, detailed Zakat,
  tax/VAT, any-to-any currency+crypto converter (live rates), tip & split, salary, unit-price compare,
  electricity bill estimate, fuel cost, gold (ভরি/আনা/রতি)
- 🏠 জমি ও নির্মাণ (2) — land (শতাংশ/কাঠা/বিঘা/একর/ছটাক/গণ্ডা),
  wall construction estimate
- 🎓 পড়াশোনা (5) — GPA/CGPA, marks & grade, percentage, average, ratio
- ❤️ শরীর (6) — BMI, BMR, age, water intake, sleep cycles,
  birthday countdown
- 🔄 Converter (9) — length, weight, temperature, area, volume,
  speed, time, data + download time, cooking measures
- 🧮 গণিত (7) — GCD/LCM, prime, fraction, power & root, factorial,
  number to words (Bangla + English), Roman numerals
- ⏱️ সময় (3) — stopwatch with laps + timer with presets and alarm,
  date difference, time add/subtract
- 📝 হিসাবের খাতা (3) — calculation tape, bazar list, voice হিসাব

Search (Bangla + English, searches all categories), Favourite,
Recent, History, Dark/Mid/Light/System themes. Back returns to the
previous page; exits only from Home.

Internet is used for GitHub update checks and live currency/crypto
rates (ExchangeRate-API daily fiat rates, Binance public crypto
prices), cached offline with their date; manual rate override is
available. Prices are information only, not financial advice. Electricity
and construction results are estimates. Voice calculation uses the
phone's own speech recognition.

Design: physical-calculator body — moulded casing/bezel, brand
plate, solar strip, inset LCD panel, raised 3D keys — over a rich
gradient page, category cards, icon-card tool grid, history cards
and floating bottom navigation.

Developer: Md. Mashrafe Fardoush

## Tests
`tests/CalcEngineTest.java` — 295 JVM self-tests for arithmetic,
finance, health, converters, math and the everyday tools.
