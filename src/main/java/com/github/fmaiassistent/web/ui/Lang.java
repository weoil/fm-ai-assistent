package com.github.fmaiassistent.web.ui;

import com.vaadin.flow.server.VaadinSession;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.BeansException;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Component;

import java.text.MessageFormat;
import java.util.Locale;

@Component
public class Lang implements ApplicationContextAware {
    private static final String LOCALE_SESSION_ATTR = "fmai18n-locale";
    private static ApplicationContext appContext;
    private static MessageSource staticMessageSource;

    private final MessageSource messageSource;

    public Lang(MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    @PostConstruct
    void init() {
        staticMessageSource = this.messageSource;
    }

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        appContext = applicationContext;
    }

    public static String get(String code, Object... args) {
        if (staticMessageSource == null) {
            return code;
        }
        Locale locale = currentLocale();
        String message = staticMessageSource.getMessage(code, null, code, locale);
        if (args == null || args.length == 0) {
            return message;
        }
        return MessageFormat.format(message, args);
    }

    public static Locale currentLocale() {
        VaadinSession session = VaadinSession.getCurrent();
        if (session != null) {
            Locale sessionLocale = (Locale) session.getAttribute(LOCALE_SESSION_ATTR);
            if (sessionLocale != null) {
                return sessionLocale;
            }
        }
        String lang = System.getProperty("user.language", "en");
        if ("zh".equals(lang)) {
            return Locale.CHINESE;
        }
        return Locale.ENGLISH;
    }

    public static void setLocale(Locale locale) {
        VaadinSession session = VaadinSession.getCurrent();
        if (session != null) {
            session.setAttribute(LOCALE_SESSION_ATTR, locale);
        }
    }

    public static boolean isChinese() {
        return "zh".equals(currentLocale().getLanguage());
    }
}
