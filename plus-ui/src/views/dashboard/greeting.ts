/** 首页按客户端本地时间显示问候语。 */
export const greetingForHour = (hour: number): string => {
  if (hour < 6) {
    return '凌晨好';
  }
  if (hour < 12) {
    return '上午好';
  }
  if (hour < 14) {
    return '中午好';
  }
  if (hour < 18) {
    return '下午好';
  }
  return '晚上好';
};

export const buildGreeting = (date: Date, name?: string): string => {
  const displayName = (name || '').trim() || '欢迎回来';
  return `${greetingForHour(date.getHours())}，${displayName}！`;
};
