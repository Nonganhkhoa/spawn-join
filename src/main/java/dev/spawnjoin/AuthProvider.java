package dev.spawnjoin;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.*;

/** Optional, reflection-only adapters for authentication plugins; no auth-plugin dependency is required. */
final class AuthProvider {
    private record Definition(boolean enabled,String key,List<String> pluginNames,List<String> apiClasses) {}
    private final SpawnJoin plugin;

    AuthProvider(SpawnJoin plugin){this.plugin=plugin;}

    List<String> detectedProviders() {
        List<String> found=new ArrayList<>();
        Set<Plugin> seen=Collections.newSetFromMap(new IdentityHashMap<>());
        for(Definition definition:definitions()) {
            Plugin authPlugin=definition.enabled()?findPlugin(definition.pluginNames()):null;
            if(authPlugin!=null&&seen.add(authPlugin))found.add(definition.key());
        }
        return found;
    }

    /** Returns null when no configured provider exposes a recognized auth-state method. */
    Boolean isAuthenticated(Player player) {
        if(!plugin.settings().authPluginChecksEnabled)return true;
        boolean detected=false;
        Set<Plugin> checked=Collections.newSetFromMap(new IdentityHashMap<>());
        for(Definition definition:definitions()) {
            if(!definition.enabled())continue;
            Plugin authPlugin=findPlugin(definition.pluginNames());
            if(authPlugin==null||!checked.add(authPlugin))continue;
            Boolean result=check(authPlugin,definition.apiClasses(),player);
            if(result==null)continue;
            detected=true;
            if(!result)return false;
        }
        return detected?Boolean.TRUE:null;
    }

    private List<Definition> definitions() {
        Settings s=plugin.settings();
        List<Definition> list=new ArrayList<>();
        if(s.authNLogin)list.add(new Definition(true,"nLogin",List.of("nLogin","nlogin"),List.of(
                "com.nickuc.login.api.nLoginAPI","com.nickuc.login.api.NLoginAPI","com.nickuc.login.api.LoginAPI")));
        if(s.authNLoginPremium)list.add(new Definition(true,"nLogin Premium",List.of("nLoginPremium","nLogin-Premium","nLogin Premium","nLogin"),List.of(
                "com.nickuc.login.api.nLoginAPI","com.nickuc.login.api.NLoginAPI","com.nickuc.login.api.LoginAPI")));
        if(s.authAuthMe)list.add(new Definition(true,"AuthMe",List.of("AuthMe","AuthMeReloaded"),List.of(
                "fr.xephi.authme.api.v3.AuthMeApi","fr.xephi.authme.api.v2.AuthMeApi")));
        if(s.authLibreLogin)list.add(new Definition(true,"LibreLogin",List.of("LibreLogin"),List.of(
                "su.nightexpress.librelogin.api.LibreLoginAPI","su.nightexpress.librelogin.api.LibreLogin")));
        if(s.authLoginSecurity)list.add(new Definition(true,"LoginSecurity",List.of("LoginSecurity"),List.of(
                "com.lenis0012.bukkit.loginsecurity.api.LoginSecurityApi")));
        if(s.authOpenLogin)list.add(new Definition(true,"OpenLogin",List.of("OpenLogin"),List.of(
                "com.lenis0012.bukkit.loginsecurity.api.LoginSecurityApi")));
        if(!s.authOtherPluginNames.isEmpty())list.add(new Definition(true,"custom",s.authOtherPluginNames,s.authOtherApiClasses));
        return list;
    }

    private Plugin findPlugin(List<String> names) {
        for(String name:names) {
            Plugin p=Bukkit.getPluginManager().getPlugin(name);
            if(p!=null&&p.isEnabled())return p;
        }
        return null;
    }

    private Boolean check(Plugin authPlugin,List<String> apiClasses,Player player) {
        List<String> methods=plugin.settings().authCheckMethods;
        Boolean direct=call(authPlugin,authPlugin.getClass(),player,methods);
        if(direct!=null)return direct;
        for(String className:apiClasses) {
            try {
                Class<?> api=Class.forName(className,false,authPlugin.getClass().getClassLoader());
                for(String factoryName:List.of("getApi","getAPI","getInstance","getApiInstance")) {
                    try {
                        Method factory=api.getMethod(factoryName);
                        if(!Modifier.isStatic(factory.getModifiers()))continue;
                        Object instance=factory.invoke(null);
                        Boolean answer=call(instance,instance==null?api:instance.getClass(),player,methods);
                        if(answer!=null)return answer;
                    } catch(ReflectiveOperationException ignored) {}
                }
                Boolean staticAnswer=call(null,api,player,methods);
                if(staticAnswer!=null)return staticAnswer;
            } catch(ClassNotFoundException|LinkageError ignored) {}
        }
        return null;
    }

    private Boolean call(Object target,Class<?> type,Player player,List<String> methodNames) {
        if(type==null)return null;
        for(Method method:type.getMethods()) {
            if(!methodNames.contains(method.getName()))continue;
            if(target==null&&!Modifier.isStatic(method.getModifiers()))continue;
            Object[] args=arguments(method.getParameterTypes(),player);
            if(args==null)continue;
            try {
                Object value=method.invoke(target,args);
                if(value instanceof Boolean result)return result;
            } catch(ReflectiveOperationException|RuntimeException ignored) {}
        }
        return null;
    }

    private Object[] arguments(Class<?>[] parameterTypes,Player player) {
        if(parameterTypes.length!=1)return null;
        Class<?> type=parameterTypes[0];
        if(type.isInstance(player))return new Object[]{player};
        if(type==UUID.class)return new Object[]{player.getUniqueId()};
        if(type==String.class)return new Object[]{player.getName()};
        return null;
    }
}
