package com.minilink.listener;

import com.minilink.async.ClickEventExecutor;
import com.minilink.config.DatabaseConfig;
import com.minilink.config.RedisConfig;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@WebListener
public class ApplicationListener implements ServletContextListener {
    private static final Logger logger = LoggerFactory.getLogger(ApplicationListener.class);

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        logger.info("Starting MiniLink application resources...");
        DatabaseConfig.init();
        RedisConfig.init();
        ClickEventExecutor.init();
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        logger.info("Shutting down MiniLink application resources...");
        ClickEventExecutor.shutdown();
        RedisConfig.close();
        DatabaseConfig.close();
    }
}