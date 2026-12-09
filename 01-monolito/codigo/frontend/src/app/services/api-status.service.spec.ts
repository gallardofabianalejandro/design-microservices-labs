import { ApiStatusService } from './api-status.service';

describe('ApiStatusService', () => {
  beforeEach(() => vi.useFakeTimers());
  afterEach(() => vi.useRealTimers());

  it('slow_whenRequestPendingLongerThanThreshold_thenTrueUntilItEnds', () => {
    const status = new ApiStatusService();

    status.start();
    expect(status.slow()).toBe(false);
    vi.advanceTimersByTime(ApiStatusService.SLOW_AFTER_MS + 1);
    expect(status.slow()).toBe(true);

    status.end();
    expect(status.slow()).toBe(false);
  });

  it('slow_whenRequestEndsQuickly_thenNeverTurnsOn', () => {
    const status = new ApiStatusService();

    status.start();
    status.end();
    vi.advanceTimersByTime(ApiStatusService.SLOW_AFTER_MS * 2);

    expect(status.slow()).toBe(false);
  });
});
