use jni::objects::JClass;
use jni::sys::jint;
use jni::JNIEnv;

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_tsuo1951_turbonh_NativeLoader_ping(_env: JNIEnv, _class: JClass) -> jint {
    42
}
