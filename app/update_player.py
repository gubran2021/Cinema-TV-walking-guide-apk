with open('/app/applet/app/src/main/java/com/example/ui/screens/PlayerScreen.kt', 'r', encoding='utf-8') as f:
    content = f.read()

old_block = '''                                     Text(
                                         text = "السيرفرات: ${currentServer.name} (${serverIndex + 1}/${orderedServers.size})",
                                         color = if (isServersBoxFocused) Color.White else TextWhite,
                                         fontSize = 11.sp,
                                         fontWeight = FontWeight.Bold
                                     )'''

new_block = '''                                     val serverNumLabel = currentServer.name.substringAfter('(').substringBefore(')').trim().ifBlank { "سيرفر ${serverIndex + 1}" }
                                     Text(
                                         text = "السيرفرات: $serverNumLabel (${serverIndex + 1}/${orderedServers.size})",
                                         color = if (isServersBoxFocused) Color.White else TextWhite,
                                         fontSize = 11.sp,
                                         fontWeight = FontWeight.Bold
                                     )'''

if old_block in content:
    content = content.replace(old_block, new_block, 1)
    print("Replaced pill button successfully")
else:
    print("old_block not found!")

old_info = '''                        Text(
                            text = "السيرفر: ${currentServer.name}",
                            color = TextWhite,
                            fontSize = 12.sp
                        )'''

new_info = '''                        val serverNumLabelInfo = currentServer.name.substringAfter('(').substringBefore(')').trim().ifBlank { "سيرفر ${serverIndex + 1}" }
                        Text(
                            text = "السيرفر: $serverNumLabelInfo",
                            color = TextWhite,
                            fontSize = 12.sp
                        )'''

if old_info in content:
    content = content.replace(old_info, new_info, 1)
    print("Replaced info panel successfully")
else:
    print("old_info not found!")

with open('/app/applet/app/src/main/java/com/example/ui/screens/PlayerScreen.kt', 'w', encoding='utf-8') as f:
    f.write(content)
