/**
 * 生成唯一会话 ID：时间戳 + 6位随机数
 * 进入聊天页面时调用一次，页面生命周期内复用
 */
export function generateChatId() {
  const timestamp = Date.now()
  const random = Math.floor(100000 + Math.random() * 900000)
  return `${timestamp}${random}`
}
