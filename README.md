# Joney

J 的个人记支出应用：只记支出、不要余额，数据只存在本机，可导出/导入 JSON 备份。
界面为本地 HTML（app/src/main/assets/index.html），由 WebView 显示；零权限、不联网。
主题随系统深浅色 + 动态颜色（Material You 取壁纸色），打开时优先请求 120Hz 显示模式。
右下角大号记账按钮在右手拇指位；右上角统计页可翻月看分类占比、近 6 个月趋势和最大一笔。图标为抱着金币的 M。

构建（离线工具链）：
JAVA_HOME=~/workspace/.android-tools/jdk ANDROID_HOME=~/workspace/.android-tools/sdk GRADLE_USER_HOME=~/workspace/.android-tools/gradle-home GRADLE_OPTS='-Djava.net.preferIPv4Stack=true' ~/workspace/.android-tools/gradle-8.9/bin/gradle --offline -Djava.net.preferIPv4Stack=true -I ~/workspace/.android-tools/local-repo.init.gradle.kts assembleDebug


> 注：图标图片、Gradle wrapper jar 等二进制文件暂未同步到本仓库，文字源码完整；补齐二进制文件后可直接构建。签名钥匙不在仓库中，本地构建时会回退到 debug 签名。
