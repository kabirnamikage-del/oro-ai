# ORO AI — অ্যান্ড্রয়েড পার্সোনাল AI অ্যাসিস্ট্যান্ট

## ফোন থেকে APK বানানোর ধাপ (কম্পিউটার ছাড়া)

1. এই ZIP ফাইলটি ফোনের Files অ্যাপে **Extract** করুন।
2. GitHub অ্যাপ/ব্রাউজারে নতুন একটি repository খুলুন (যেমন: `oro-ai`)।
3. **Add file → Upload files** চাপুন এবং Extract করা ফোল্ডারের **ভেতরের সব ফাইল ও ফোল্ডার** আপলোড করুন, তারপর **Commit changes**।
4. **`.github` ফোল্ডারটি আপলোড না হলে** (লুকানো ফোল্ডার, ফোনে অনেক সময় বাদ পড়ে):
   - **Add file → Create new file** চাপুন
   - নামের ঘরে লিখুন: `.github/workflows/build.yml`
   - `BUILD_WORKFLOW.yml` ফাইলের সব লেখা কপি করে এখানে পেস্ট করুন, Commit করুন।
5. repository-র **Actions** ট্যাবে যান → **Build ORO AI APK** → (নিজে থেকে না চললে **Run workflow**)।
6. ৫–১০ মিনিট পর সবুজ টিক এলে ওই run খুলে নিচে **Artifacts → ORO-AI-APK** ডাউনলোড করুন।
7. ZIP Extract করে `app-debug.apk` ইনস্টল করুন (ফোন "unknown source" অনুমতি চাইলে দিন)।

## অ্যাপ চালু করার পর

**Settings** ট্যাবে:
- **OpenRouter**: API key + Model ID দিয়ে Save, তারপর Test।
- **Pollinations**: ছবির জন্য (key লাগলে enter.pollinations.ai থেকে)।
- **Voice**: বাংলা/English বেছে নিন; চাইলে ElevenLabs key + Voice ID।
- **Permissions**: Mic, Contacts, Notify বাটন চেপে অনুমতি দিন।

## বিল্ড ফেইল করলে

Actions-এ লাল ❌ run খুলুন → ব্যর্থ ধাপের error লেখাটি কপি করে আমাকে পাঠান, আমি ঠিক করে দেব।

## যা আছে / নেই

অ্যাপের **Status** ট্যাবে প্রতিটি feature-এর সৎ অবস্থা লেখা আছে।
এখনো নেই: Camera/Vision, Wake word, Background service, Image editing।
