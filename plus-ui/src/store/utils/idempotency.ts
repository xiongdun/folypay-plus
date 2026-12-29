import { createRequestId } from '@/utils/crypto';

export function createStoreRequestId(prefix: 'order' | 'delivery' | 'collect'): string {
  return createRequestId(prefix);
}

function canonical(value: unknown): unknown {
  if (Array.isArray(value)) return value.map(canonical);
  if (value && typeof value === 'object') {
    return Object.keys(value as Record<string, unknown>)
      .toSorted()
      .reduce<Record<string, unknown>>((result, key) => {
        result[key] = canonical((value as Record<string, unknown>)[key]);
        return result;
      }, {});
  }
  return value;
}

/** 同一建单请求号只绑定一份业务内容；内容变化后必须换新请求号。 */
export function stableCommandKey(command: object): string {
  return JSON.stringify(canonical(command));
}

/** 同一业务动作共享 Promise 和 requestId；失败后仍可由调用方按原 requestId 查单。 */
export class StableRequest<TCommand extends object, TResult> {
  private running?: Promise<TResult>;

  constructor(
    private readonly command: TCommand,
    private readonly action: (command: TCommand) => Promise<TResult>
  ) {}

  get requestId(): string {
    const command = this.command as { requestId?: string; deliveryRequestId?: string };
    return command.requestId || command.deliveryRequestId || '';
  }

  execute(): Promise<TResult> {
    if (!this.running) {
      const action = this.action({ ...this.command });
      this.running = action;
      // 已失败的建单可用同一命令和 requestId 重试；并发期间仍共享同一 Promise。
      void action.catch(() => {
        if (this.running === action) this.running = undefined;
      });
    }
    return this.running;
  }
}
