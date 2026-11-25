package com.yuki.realtimeservice.websocket;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;
import io.netty.handler.timeout.IdleStateHandler;
import io.netty.util.NettyRuntime;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.core.KafkaTemplate;

@Configuration
@RequiredArgsConstructor
public class NettyService {
    
    private final int port = 9101;
    
    private final NioEventLoopGroup bossGroup = new NioEventLoopGroup(1);
    
    private final NioEventLoopGroup workerGroup = new NioEventLoopGroup(NettyRuntime.availableProcessors() * 2);
    
    private final KafkaTemplate<String, String> kafkaTemplate;
    
//    private final StringRedisTemplate stringRedisTemplate;
    
//    public NettyService(StringRedisTemplate stringRedisTemplate) {
//        this.stringRedisTemplate = stringRedisTemplate;
//    }
    
    @PostConstruct
    public void start() throws InterruptedException {
        run();
    }
    
    public void run() throws InterruptedException {
        ServerBootstrap serverBootstrap = new ServerBootstrap();
        serverBootstrap.group(bossGroup, workerGroup)
                .channel(NioServerSocketChannel.class)
                .childHandler(new ChannelInitializer<SocketChannel>() {
                    
                    @Override
                    public void initChannel(SocketChannel socketChannel) throws Exception {
                        
                        ChannelPipeline channelPipeline = socketChannel.pipeline();
                        channelPipeline.addLast(new IdleStateHandler(15, 0, 0));
                        channelPipeline.addLast(new HttpServerCodec()); // 编解码
                        channelPipeline.addLast(new HttpObjectAggregator(65536)); // 请求头长度
//                        channelPipeline.addLast(new WebSocketAuthHeader(stringRedisTemplate));
                        channelPipeline.addLast(new WebSocketServerProtocolHandler("/ws/netty")); // 通道连接访问地址
                        channelPipeline.addLast(new WebSocketHandler(kafkaTemplate));
                    }
                });
        // 监听端口
        serverBootstrap.bind(port).sync();
    }

    // 服务关闭后释放资源
    @PreDestroy
    public void destroy() {
        bossGroup.shutdownGracefully();
        workerGroup.shutdownGracefully();
    }

}
