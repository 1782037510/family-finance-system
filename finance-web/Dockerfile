# 前端镜像：Nginx 托管 Vue 打包产物 + 反向代理后端
#
# 说明：dist 由 CI / 本地 `npm run build` 生成后再打进镜像，
# 不在镜像里跑 npm install —— 原因同后端：依赖下载不稳定、镜像体积暴涨、
# 且企业里"构建产物"与"运行镜像"分离，产物可单独归档、可回滚。
FROM nginx:1.27-alpine

LABEL maintainer="finance-project" \
      description="家庭财务系统前端（静态资源 + 反向代理）"

ENV TZ=Asia/Shanghai

# 替换默认站点配置
RUN rm -f /etc/nginx/conf.d/default.conf
COPY nginx.conf /etc/nginx/conf.d/default.conf

# 静态产物
COPY dist/ /usr/share/nginx/html/

EXPOSE 80

HEALTHCHECK --interval=15s --timeout=3s --start-period=5s --retries=3 \
    CMD wget -q --spider http://127.0.0.1/healthz || exit 1

CMD ["nginx", "-g", "daemon off;"]
