// Example day used only by the illustrations: Lahore, 26 November, at 13:30.
// Not computed. Live times come from the shared core in the city pages.
// `arc` is the position on the sun-path drawing in degrees: 180 is the eastern horizon, 90 the top, 0 the western
// horizon; values past the horizon sit below it.
export type PrayerKey = 'fajr' | 'sunrise' | 'dhuhr' | 'asr' | 'maghrib' | 'isha';

export const SAMPLE_DAY = {
  sunArc: 61,
  qibla: 260, // great-circle bearing from Lahore (31.55 N, 74.34 E) to the Kaaba
  prayers: [
    { key: 'fajr', time: '05:21', arc: 200, state: 'prayed' },
    { key: 'sunrise', time: '06:46', arc: 180, state: 'info' },
    { key: 'dhuhr', time: '11:58', arc: 90, state: 'now' },
    { key: 'asr', time: '14:36', arc: 40, state: 'next', hanafi: '15:13' },
    { key: 'maghrib', time: '17:09', arc: 0, state: 'next' },
    { key: 'isha', time: '18:35', arc: 340, state: 'next' },
  ],
} as const satisfies {
  sunArc: number;
  qibla: number;
  prayers: readonly { key: PrayerKey; time: string; arc: number; state: string; hanafi?: string }[];
};
