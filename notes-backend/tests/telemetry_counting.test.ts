import { describe, expect, it } from 'vitest';

import { summarizeActivity, type ActivityRow } from '../src/routes/telemetry';

const row = (day: string, install: string, user: number | null, sessions = 1, dur = 60): ActivityRow => ({
    day_bucket: day,
    install_id: install,
    user_id: user,
    sessions_count: sessions,
    duration_sec: dur,
});

describe('admin counting: people, not rows', () => {
    it('one account opening the app twice on one device is ONE person', () => {
        const st = summarizeActivity([row('2026-12-17', 'devA', 7, 5, 300)], '2026-12-17', '2026-12-17');
        expect(st.people).toBe(1);
        expect(st.accounts).toBe(1);
        expect(st.guests).toBe(0);
        expect(st.devices).toBe(1);
        expect(st.sessions_count).toBe(5);
    });

    it('same account on phone + web is one person on two devices', () => {
        const st = summarizeActivity(
            [row('2026-12-17', 'phone', 7), row('2026-12-17', 'web', 7)],
            '2026-12-17',
            '2026-12-17'
        );
        expect(st.people).toBe(1);
        expect(st.devices).toBe(2);
    });

    it('a reinstall (new install_id, same account) does not add a person', () => {
        const st = summarizeActivity(
            [row('2026-12-16', 'old', 7), row('2026-12-17', 'new', 7)],
            '2026-12-16',
            '2026-12-17'
        );
        expect(st.people).toBe(1);
        expect(st.accounts).toBe(1);
    });

    it('people = accounts + guests, and guests are only devices with no account', () => {
        const st = summarizeActivity(
            [row('2026-12-17', 'a', 1), row('2026-12-17', 'b', 2), row('2026-12-17', 'c', null), row('2026-12-17', 'd', null)],
            '2026-12-17',
            '2026-12-17'
        );
        expect(st.people).toBe(4);
        expect(st.accounts).toBe(2);
        expect(st.guests).toBe(2);
        expect(st.people).toBe(st.accounts + st.guests);
    });

    it('respects the day window', () => {
        const rows = [row('2026-12-10', 'a', 1), row('2026-12-17', 'b', 2)];
        expect(summarizeActivity(rows, '2026-12-17', '2026-12-17').people).toBe(1);
        expect(summarizeActivity(rows, '2026-12-10', '2026-12-17').people).toBe(2);
    });
});
