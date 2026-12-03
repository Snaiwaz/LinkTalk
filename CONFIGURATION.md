# 本地配置与敏感信息

各服务的 `src/main/resources/application.yaml` 包含本地连接信息，已被 Git 忽略。
现有本地配置保留了原 JWT 密钥和密码盐，本次迁移不改变密码计算方式。
修改前的文件在被忽略的 `.local-backups/` 目录中，可按原路径恢复；备份包含敏感值，不要分享。

## 新环境运行

1. 将需要启动的模块中的 `application-example.yaml` 复制为同目录的 `application.yaml`。
2. 在 IDEA 的运行配置或进程环境中设置示例引用的环境变量。
   Spring Boot 不会自动加载 `.env` 文件。
3. UserService、GateWay、RealTimeService 必须使用相同的 `JWT_SECRET`。
   它是 Base64 编码的密钥，解码后至少 32 字节，缺失或过弱时认证组件会初始化失败。
4. UserService 需要 `PASSWORD_SALT`。连接已有数据库时必须保持原值，不能随意重新生成。

主要环境变量：

| 用途 | 环境变量 |
| --- | --- |
| JWT 签名 | `JWT_SECRET` |
| 现有密码哈希兼容 | `PASSWORD_SALT` |
| MySQL | `DB_URL`、`DB_USERNAME`、`DB_PASSWORD` |
| Redis | `REDIS_HOST`、`REDIS_PASSWORD` |
| Kafka / Nacos | `KAFKA_SERVERS`、`NACOS_SERVER` |
| 邮件 | `MAIL_HOST`、`MAIL_USERNAME`、`MAIL_PASSWORD` |
| MinIO | `MINIO_URL`、`MINIO_ACCESS_KEY`、`MINIO_SECRET_KEY` |
| Canal | `CANAL_HOST`、`CANAL_USERNAME`、`CANAL_PASSWORD` |

仅需设置所运行模块实际引用的变量；没有密码的本地服务可显式设置为空。
示例文件中的 localhost 地址仅作示例，需要按实际环境调整。

## 密钥迁移和轮换

已有本地配置中的 `security.jwt.secret`、`security.password.salt` 保存了迁移前的值。
如要改用环境变量，将这两项分别改为 `${JWT_SECRET}`、`${PASSWORD_SALT}`，并设置对应变量。
直接配置的属性会优先于代码中的环境变量回退值。

JWT 密钥若曾公开，应在 UserService、GateWay、RealTimeService 同时更换，并重新登录。
可用 Python 的 `secrets.token_bytes(32)` 生成随机字节，再用 `base64.b64encode` 编码；
请将结果保存在密码管理器或本地运行配置中，不要提交。

本次没有重写 Git 历史，也没有自动轮换密钥。配置示例只能使用占位符，不能填入真实凭据后提交。
现有 MD5 加固定盐的密码方案暂时保留；升级密码算法应单独制定已有账号迁移方案。
