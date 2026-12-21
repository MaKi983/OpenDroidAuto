#include "channel/av/SpeechAudioServiceChannel.hpp"
#include "service/SpeechAudioService.h"

namespace service
{

SpeechAudioService::SpeechAudioService(aasdk::io::ioService& ioService, aasdk::messenger::IMessenger::Pointer messenger, projection::IAudioOutput::Pointer audioOutput, IServiceEventHandler::Pointer serviceEventHandler)
        : AudioService(ioService, nullptr, std::move(audioOutput), std::move(serviceEventHandler))
{
    channel_ = std::make_shared<aasdk::channel::av::SpeechAudioServiceChannel>(strand_, std::move(messenger));
}

SpeechAudioService::~SpeechAudioService(){
    if (Log::isVerbose()) Log_v("destructor");
    channel_.reset();
}

}