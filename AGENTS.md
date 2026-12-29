# VeilReach 工作约定

## 本地工作树

- 主仓库保留在原位。所有额外的本地 Git 工作树都放在 Codex 工作区的 `$CODEX_HOME/worktrees` 下。未设置 `CODEX_HOME` 时使用 `$HOME/.codex/worktrees`。每项任务使用独立的分支和目录，目录名可用 `veilreach-<任务名>`。
- 不在 `D:\Projects\Personal` 中创建额外工作树，也不在主仓库旁创建工作树目录。
- 使用 SSH 签名提交。测试通过、合入本地 `main` 后，核对未提交文件和任务占用情况，保留分支、会话中的归档引用及相关 PR 链接，清理闲置检出。保留当前会话正在使用的工作树。

## 构建与测试

在工作树根目录使用 `mise run build`、`mise run test` 或 `mise run check`。独立工作树可以将 `VR_DEPS` 指向主工作树的 `.local/deps`，图形测试另需 `VR_INSTANCE`。个人路径和依赖文件不提交到 Git。
