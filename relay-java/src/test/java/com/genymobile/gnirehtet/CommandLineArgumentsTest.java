/*
 * Copyright (C) 2017 Genymobile
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.genymobile.gnirehtet;

import org.junit.Assert;
import org.junit.Test;

public class CommandLineArgumentsTest {

    private static final int ACCEPT_ALL = CommandLineArguments.PARAM_SERIAL | CommandLineArguments.PARAM_DNS_SERVER
            | CommandLineArguments.PARAM_ROUTES;

    @Test
    public void testDisconnectFlag() {
        int mask = ACCEPT_ALL | CommandLineArguments.PARAM_STOP_ON_DISCONNECT;
        Assert.assertFalse(CommandLineArguments.parse(mask).shouldStopOnDisconnect());
        CommandLineArguments args = CommandLineArguments.parse(mask, "--stop-on-disconnect", "abc");
        Assert.assertTrue(args.shouldStopOnDisconnect());
        Assert.assertEquals("abc", args.getSerial());
    }

    @Test(expected = IllegalArgumentException.class)
    public void testDisconnectFlagRejectedForOtherCommands() {
        CommandLineArguments.parse(ACCEPT_ALL, "--stop-on-disconnect");
    }

    @Test
    public void testInheritNetworkIsExplicitAndIndependent() {
        int mask = ACCEPT_ALL | CommandLineArguments.PARAM_INHERIT_NETWORK | CommandLineArguments.PARAM_STOP_ON_DISCONNECT;
        Assert.assertFalse(CommandLineArguments.parse(mask, "--stop-on-disconnect").shouldInheritNetwork());
        CommandLineArguments args = CommandLineArguments.parse(mask, "abc", "--inherit-network");
        Assert.assertTrue(args.shouldInheritNetwork());
        Assert.assertFalse(args.shouldStopOnDisconnect());
        Assert.assertEquals("abc", args.getSerial());
    }

    @Test(expected = IllegalArgumentException.class)
    public void testDuplicateInheritNetwork() {
        CommandLineArguments.parse(CommandLineArguments.PARAM_INHERIT_NETWORK, "--inherit-network", "--inherit-network");
    }

    @Test(expected = IllegalArgumentException.class)
    public void testUnsupportedInheritNetwork() {
        CommandLineArguments.parse(ACCEPT_ALL, "--inherit-network");
    }

    @Test
    public void testNoArgs() {
        CommandLineArguments args = CommandLineArguments.parse(ACCEPT_ALL);
        Assert.assertNull(args.getSerial());
        Assert.assertNull(args.getDnsServers());
    }

    @Test
    public void testSerialOnly() {
        CommandLineArguments args = CommandLineArguments.parse(ACCEPT_ALL, "myserial");
        Assert.assertEquals("myserial", args.getSerial());
        Assert.assertNull(args.getDnsServers());
    }

    @Test(expected = IllegalArgumentException.class)
    public void testInvalidParameter() {
        CommandLineArguments.parse(ACCEPT_ALL, "myserial", "other");
    }

    @Test
    public void testDnsServersOnly() {
        CommandLineArguments args = CommandLineArguments.parse(ACCEPT_ALL, "-d", "8.8.8.8");
        Assert.assertNull(args.getSerial());
        Assert.assertEquals("8.8.8.8", args.getDnsServers());
    }

    @Test
    public void testSerialAndDnsServers() {
        CommandLineArguments args = CommandLineArguments.parse(ACCEPT_ALL, "myserial", "-d", "8.8.8.8");
        Assert.assertEquals("myserial", args.getSerial());
        Assert.assertEquals("8.8.8.8", args.getDnsServers());
    }

    @Test
    public void testDnsServersAndSerial() {
        CommandLineArguments args = CommandLineArguments.parse(ACCEPT_ALL, "-d", "8.8.8.8", "myserial");
        Assert.assertEquals("myserial", args.getSerial());
        Assert.assertEquals("8.8.8.8", args.getDnsServers());
    }

    @Test(expected = IllegalArgumentException.class)
    public void testSerialWithNoDnsServersParameter() {
        CommandLineArguments.parse(ACCEPT_ALL, "myserial", "-d");
    }

    @Test(expected = IllegalArgumentException.class)
    public void testNoDnsServersParameter() {
        CommandLineArguments.parse(ACCEPT_ALL, "-d");
    }

    @Test
    public void testRoutesParameter() {
        CommandLineArguments args = CommandLineArguments.parse(ACCEPT_ALL, "-r", "1.2.3.0/24");
        Assert.assertEquals("1.2.3.0/24", args.getRoutes());
    }

    @Test(expected = IllegalArgumentException.class)
    public void testNoRoutesParameter() {
        CommandLineArguments.parse(ACCEPT_ALL, "-r");
    }
}
