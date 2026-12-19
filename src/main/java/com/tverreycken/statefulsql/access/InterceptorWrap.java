package com.tverreycken.statefulsql.access;

import com.tverreycken.statefulsql.DatabaseSingleton;
import net.bytebuddy.implementation.bind.annotation.*;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class InterceptorWrap<T> {

    private static final Map<UUID, Object> dirtyPageCache = new HashMap<>();


    public InterceptorWrap() {
    }

    @RuntimeType
    public Object intercept(
            @This Object self,
            @Origin Method method,
            @AllArguments Object[] args) throws Throwable {
        Class<?> clazz = self.getClass();

        Field field2 = clazz.getDeclaredField("autoFlushId");
        UUID uuid = (UUID) field2.get(self);

        /*
        * objects are equal when their UUID is equal, so the default hashCode must match this
        * */
        if (method.getName().equals("hashCode") && method.getDeclaringClass() == Object.class){
            return uuid.hashCode();
        }

        boolean alreadyDirty = false;

        T instance;
        if (DatabaseSingleton.getInstance().getRemoveCache().containsKey(uuid)) {
            instance = (T) DatabaseSingleton.getInstance().getRemoveCache().get(uuid);
        }else if(dirtyPageCache.containsKey(uuid)){
            alreadyDirty = true;
            instance = (T) dirtyPageCache.get(uuid);

        }else{
            /*
             * when item in sql database
             * */
            Class<?> clazzOriginal = DatabaseSingleton.getInstance().getRealClass(uuid);
            instance = DatabaseSingleton.getInstance().getObjectByKey(uuid, clazzOriginal);

            dirtyPageCache.put(uuid, instance);
        }


        if (method.getName().equals("equals") && args.length == 1) {
            Object other = args[0];

            /*
            * equals changes nothing, so the page is not dirty
            * */
            if (!alreadyDirty){
                dirtyPageCache.remove(uuid);
            }

            if (other == null) return false;

            try {
                Field uuidField = clazz.getDeclaredField("autoFlushId");
                Field uui2dField = other.getClass().getDeclaredField("autoFlushId");
                uuidField.setAccessible(true);
                UUID thisUuid = (UUID) uuidField.get(self);
                UUID otherUuid = (UUID) uui2dField.get(other);

                return thisUuid.equals(otherUuid);
            } catch (NoSuchFieldException | IllegalAccessException e) {
                //TODO the direction should depend on which option is missing the field
                return other.equals(instance);
            }
        }


        // call original method safely
        method.setAccessible(true);

        Throwable exception = null;

        Object result = null;
        try {
            result = method.invoke(instance, args);
        }catch (InvocationTargetException e){
            exception = e.getCause();
        }


        /*
        * when this intercept call made the page dirty, flush again and remove dirty when done with operation
        * */
        if(!alreadyDirty){
            try {
                /*
                * Flush changes made to object, a removed object has no row to update
                * */
                if (!DatabaseSingleton.getInstance().getRemoveCache().containsKey(uuid)){
                    DatabaseSingleton.getInstance().update(uuid, instance);
                }
            }finally {
                dirtyPageCache.remove(uuid);
            }
        }

        if (exception != null){
            throw exception;
        }

        /*
        * 'return this' must give the tracked object, so chained calls are stored too
        * */
        return result == instance ? self : result;
    }
}