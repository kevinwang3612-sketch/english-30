# 打卡小工具（Android）

主畫面小工具：運動記分鐘、泡腳記次數，跟打卡網站共用同一個 GitHub Gist。不需要 Claude 也能使用。

- 改完 `android/` 裡的檔案並推到 main，GitHub Actions 會自動測試、打包、簽署並發布。
- 安裝檔：<https://github.com/kevinwang3612-sketch/english-30/releases/latest/download/checkin.apk>
- 簽署金鑰放在 repo 的 Secret `APP_KEY`（格式：`密碼.金鑰的base64`）。金鑰遺失就無法直接更新，只能移除重裝。
- 測試畫面在 `app-build` 分支。
