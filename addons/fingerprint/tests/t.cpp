#include <endian.h>
#include <sys/endian.h>
#include "Fingerprint.h"
#include <android/binder_manager.h>
#include <cstdio>
#include <cassert>
using namespace aidl::android::hardware::biometrics::fingerprint;
namespace fp = aidl::android::hardware::biometrics::fingerprint;
static int fails=0,auths=0,groups=0; static std::string path; static int enrolls=0; static hw_auth_token_t T; static bool openOk=false; static fingerprint_notify_t N;
struct AStatus{int c;}; struct AIBinder{int r=1;}; struct AIBinder_DeathRecipient{};struct AIBinder_Weak{AIBinder*b;}; struct AIBinder_Class{};
extern "C"{
AStatus* AStatus_newOk(){return new AStatus{0};} AStatus* AStatus_fromExceptionCode(int c){return new AStatus{c};}
AStatus* AStatus_fromServiceSpecificError(int c){return new AStatus{c};} bool AStatus_isOk(const AStatus*s){return s->c==0;} void AStatus_delete(AStatus*s){delete s;}
AIBinder_DeathRecipient* AIBinder_DeathRecipient_new(AIBinder_DeathRecipient_onBinderDied){return new AIBinder_DeathRecipient;} void AIBinder_DeathRecipient_delete(AIBinder_DeathRecipient*d){delete d;}
AIBinder* AIBinder_new(const AIBinder_Class*,void*){return new AIBinder;} void AIBinder_incStrong(AIBinder*){} void AIBinder_decStrong(AIBinder*){}
AIBinder_Weak* AIBinder_Weak_new(AIBinder*b){return new AIBinder_Weak{b};} void AIBinder_Weak_delete(AIBinder_Weak*w){delete w;} AIBinder* AIBinder_Weak_promote(AIBinder_Weak*w){return w->b;}
int AIBinder_linkToDeath(AIBinder*,AIBinder_DeathRecipient*,void*){return 0;} void AIBinder_markVintfStability(AIBinder*){}
AIBinder_Class* AIBinder_Class_define(const char*,AIBinder_Class_onCreate,AIBinder_Class_onDestroy,AIBinder_Class_onTransact){return new AIBinder_Class;}
void AIBinder_Class_setOnDump(AIBinder_Class*,AIBinder_onDump){} void AIBinder_Class_setHandleShellCommand(AIBinder_Class*,AIBinder_handleShellCommand){}
static fingerprint_device_t D;
static int op(const hw_module_t*,const char*,hw_device_t**d){fails++; if(!openOk)return -22; D.common.version=0x201;
 D.set_notify=[](fingerprint_device*,fingerprint_notify_t n){N=n;return 0;}; D.set_active_group=[](fingerprint_device*,uint32_t,const char*p){groups++;path=p;return 0;};
 D.enroll=[](fingerprint_device*,const hw_auth_token_t*h,uint32_t,uint32_t){T=*h;enrolls++;return 0;}; D.pre_enroll=[](fingerprint_device*)->uint64_t{return 0x1234;}; D.authenticate=[](fingerprint_device*,uint64_t,uint32_t){auths++;return 0;}; D.enumerate=[](fingerprint_device*){return 0;}; *d=&D.common; return 0;}
static hw_module_methods_t M={op}; static hw_module_t H;
int hw_get_module(const char*,const hw_module_t**m){H.methods=&M;*m=&H;return 0;}
}
struct Cb: ISessionCallbackDefault { int err=0; ndk::ScopedAStatus onError(Error,int)override{err++;return ndk::ScopedAStatus::ok();} int succ=0,fail=0,timed=0,perm=0,enr=0; 
 ndk::ScopedAStatus onAuthenticationFailed()override{fail++;return ndk::ScopedAStatus::ok();}
 ndk::ScopedAStatus onAuthenticationSucceeded(int,const aidl::android::hardware::keymaster::HardwareAuthToken&h)override{assert(h.mac.size()==32);succ++;return ndk::ScopedAStatus::ok();}
 ndk::ScopedAStatus onLockoutTimed(int64_t t)override{assert(t>0&&t<=10000);timed++;return ndk::ScopedAStatus::ok();}
 ndk::ScopedAStatus onEnrollmentProgress(int,int r)override{enr=r;return ndk::ScopedAStatus::ok();}
 ndk::SpAIBinder asBinder()override{return ndk::SpAIBinder(new AIBinder);} };
#define OK(c) do{ if(!(c)){printf("FAIL line %d: %s\n",__LINE__,#c);fflush(stdout);_exit(1);} }while(0)
int main(){ auto cfg=std::make_shared<FingerprintConfig>(); cfg->init();
 {auto f=ndk::SharedRefBase::make<Fingerprint>(cfg); std::vector<SensorProps> v(1); std::shared_ptr<ISession> s; OK(fails==3); OK(f->getSensorProps(&v).isOk()); OK(v.empty()); OK(!f->createSession(0,0,ndk::SharedRefBase::make<Cb>(),&s).isOk());}
 openOk=true; auto f=ndk::SharedRefBase::make<Fingerprint>(cfg); std::vector<SensorProps> v; f->getSensorProps(&v); OK(v.size()==1); OK(v[0].sensorType==FingerprintSensorType::REAR); OK((int)v[0].commonProps.sensorStrength==2);
 auto cb=ndk::SharedRefBase::make<Cb>(); std::shared_ptr<ISession> s; OK(f->createSession(0,0,cb,&s).isOk()); OK(path=="/data/vendor_de/0/fpdata/"); std::shared_ptr<ICancellationSignal> c;
 fingerprint_msg_t m{}; m.type=FINGERPRINT_TEMPLATE_ENROLLING; m.data.enroll.samples_remaining=7; N(&m); OK(cb->enr==7);
 {aidl::android::hardware::keymaster::HardwareAuthToken h; h.challenge=0x1234; h.userId=77; h.authenticatorId=88; h.authenticatorType=aidl::android::hardware::keymaster::HardwareAuthenticatorType::PASSWORD; h.timestamp.milliSeconds=99; s->generateChallenge();
 s->enroll(h,&c); OK(enrolls==0&&cb->err==1&&c); h.mac.assign(32,0xAB); s->enroll(h,&c); OK(enrolls==1&&cb->err==1); OK(T.version==0); OK(T.challenge==0x1234&&T.user_id==77&&T.authenticator_id==88); OK(T.authenticator_type==htobe32(1)&&T.timestamp==htobe64(99)); OK(T.hmac[0]==0xAB&&T.hmac[31]==0xAB);}
 s->authenticate(1,&c); OK(auths==1); m={}; m.type=FINGERPRINT_AUTHENTICATED; m.data.authenticated.finger.fid=5; N(&m); OK(cb->succ==1);
 for(int i=0;i<5;i++){m.data.authenticated.finger.fid=0;N(&m);} OK(cb->fail==5); OK(cb->timed==1); s->authenticate(1,&c); OK(auths==1); OK(cb->timed==2); OK(c!=nullptr);
 s->resetLockout({}); s->authenticate(1,&c); OK(auths==2); puts("ALL PASS"); fflush(stdout); _exit(0);}
