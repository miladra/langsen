use std::ffi::{CStr, CString, c_char, c_void};
use std::ptr;

use jni::JNIEnv;
use jni::objects::{JClass, JFloatArray, JString};
use jni::sys::{jfloatArray, jlong, jstring};

unsafe extern "C" {
    fn tinyasr_load_file(
        asr_path: *const c_char,
        vad_path: *const c_char,
        err: *mut c_char,
        err_len: usize,
    ) -> *mut c_void;
    fn tinyasr_free(models: *mut c_void);
    fn tinyasr_session_new(
        models: *const c_void,
        lang: *const c_char,
        clock: Option<extern "C" fn() -> f64>,
        beam: u32,
        low_cpu: i32,
        err: *mut c_char,
        err_len: usize,
    ) -> *mut c_void;
    fn tinyasr_session_push(session: *mut c_void, pcm: *const f32, n: usize) -> *const c_char;
    fn tinyasr_session_finish(session: *mut c_void) -> *const c_char;
    fn tinyasr_session_free(session: *mut c_void);
}

fn throw(env: &mut JNIEnv<'_>, message: impl AsRef<str>) {
    let _ = env.throw_new("java/lang/IllegalStateException", message.as_ref());
}

fn handle_error(buffer: &[c_char]) -> String {
    let ptr = buffer.as_ptr();
    if ptr.is_null() {
        return "TinyASR failed without providing an error message".to_string();
    }
    unsafe { CStr::from_ptr(ptr) }.to_string_lossy().into_owned()
}

fn result_string(env: &mut JNIEnv<'_>, result: *const c_char) -> jstring {
    let text = if result.is_null() {
        String::new()
    } else {
        unsafe { CStr::from_ptr(result) }.to_string_lossy().into_owned()
    };
    match env.new_string(text) {
        Ok(value) => value.into_raw(),
        Err(error) => {
            throw(env, error.to_string());
            ptr::null_mut()
        }
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_langsen_platform_TinyAsrNative_loadModels(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    asr_path: JString<'_>,
    vad_path: JString<'_>,
) -> jlong {
    let _ = tinyasr::version();
    let asr_path: String = match env.get_string(&asr_path) {
        Ok(value) => value.into(),
        Err(error) => {
            throw(&mut env, error.to_string());
            return 0;
        }
    };
    let vad_path: String = match env.get_string(&vad_path) {
        Ok(value) => value.into(),
        Err(error) => {
            throw(&mut env, error.to_string());
            return 0;
        }
    };
    let (Ok(asr_path), Ok(vad_path)) = (CString::new(asr_path), CString::new(vad_path)) else {
        throw(&mut env, "TinyASR model path contains a null character");
        return 0;
    };

    let mut err = [0 as c_char; 512];
    let models = unsafe {
        tinyasr_load_file(
            asr_path.as_ptr(),
            vad_path.as_ptr(),
            err.as_mut_ptr(),
            err.len(),
        )
    };
    if models.is_null() {
        throw(&mut env, handle_error(&err));
        0
    } else {
        models as jlong
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_langsen_platform_TinyAsrNative_createSession(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    models: jlong,
    language: JString<'_>,
) -> jlong {
    if models == 0 {
        throw(&mut env, "TinyASR models are not loaded");
        return 0;
    }
    let language: String = match env.get_string(&language) {
        Ok(value) => value.into(),
        Err(error) => {
            throw(&mut env, error.to_string());
            return 0;
        }
    };
    let language = match CString::new(language) {
        Ok(value) => value,
        Err(_) => {
            throw(&mut env, "TinyASR language contains a null character");
            return 0;
        }
    };

    let mut err = [0 as c_char; 512];
    let session = unsafe {
        tinyasr_session_new(
            models as *const c_void,
            language.as_ptr(),
            None,
            0,
            1,
            err.as_mut_ptr(),
            err.len(),
        )
    };
    if session.is_null() {
        throw(&mut env, handle_error(&err));
        0
    } else {
        session as jlong
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_langsen_platform_TinyAsrNative_push(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    session: jlong,
    pcm: jfloatArray,
) -> jstring {
    if session == 0 {
        throw(&mut env, "TinyASR session is not open");
        return ptr::null_mut();
    }
    let array = unsafe { JFloatArray::from_raw(pcm) };
    let samples = match env.get_array_length(&array) {
        Ok(length) => {
            let mut samples = vec![0.0; length as usize];
            if let Err(error) = env.get_float_array_region(&array, 0, &mut samples) {
                throw(&mut env, error.to_string());
                return ptr::null_mut();
            }
            samples
        }
        Err(error) => {
            throw(&mut env, error.to_string());
            return ptr::null_mut();
        }
    };
    let result = unsafe {
        tinyasr_session_push(session as *mut c_void, samples.as_ptr(), samples.len())
    };
    result_string(&mut env, result)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_langsen_platform_TinyAsrNative_finish(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    session: jlong,
) -> jstring {
    if session == 0 {
        throw(&mut env, "TinyASR session is not open");
        return ptr::null_mut();
    }
    let result = unsafe { tinyasr_session_finish(session as *mut c_void) };
    result_string(&mut env, result)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_langsen_platform_TinyAsrNative_freeSession(
    _env: JNIEnv<'_>,
    _class: JClass<'_>,
    session: jlong,
) {
    if session != 0 {
        unsafe { tinyasr_session_free(session as *mut c_void) };
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_langsen_platform_TinyAsrNative_freeModels(
    _env: JNIEnv<'_>,
    _class: JClass<'_>,
    models: jlong,
) {
    if models != 0 {
        unsafe { tinyasr_free(models as *mut c_void) };
    }
}
